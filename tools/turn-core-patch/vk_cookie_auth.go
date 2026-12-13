package main

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"log"
	"net/url"
	"strings"
	"strconv"
	"sync"
	"time"

	fhttp "github.com/bogdanfinn/fhttp"
	tlsclient "github.com/bogdanfinn/tls-client"
	"github.com/bogdanfinn/tls-client/profiles"
	"github.com/google/uuid"
)

const (
	vkCookieWebAppID = "6287487"
	vkCookieAPIVersion = "5.280"
	vkCookieAppVersion = "1.1"
	vkCookieDefaultOKAppKey = "CGMMEJLGDIHBABABA"
	vkCookieHost = "vk.ru"
)

type vkCookieCallCredentials struct {
	username string
	password string
	addresses []string
	expiresAt time.Time
}

type vkCookieRelaySlot struct {
	callIndex int
	address string
}

var vkCookieAuth = struct {
	mu sync.Mutex
	enabled bool
	header string
	links []string
	nextLink int
	calls map[int]*vkCookieCallCredentials
	slots []vkCookieRelaySlot
	seen map[string]bool
}{
	calls: make(map[int]*vkCookieCallCredentials),
	seen: make(map[string]bool),
}

func configureVKCookieAuth(cookieHeader string, links []string) error {
	cookieHeader = strings.TrimSpace(cookieHeader)
	if !strings.Contains(cookieHeader, "remixsid=") || !strings.Contains(cookieHeader, "p=") {
		return errors.New("VK account session is incomplete: remixsid and p cookies are required")
	}
	if len(links) == 0 {
		return errors.New("VK account auth requires at least one VK Call link")
	}
	normalized := make([]string, 0, len(links))
	for _, raw := range links {
		id, err := vkCookieJoinLinkID(raw)
		if err != nil {
			return err
		}
		normalized = append(normalized, id)
	}
	vkCookieAuth.mu.Lock()
	vkCookieAuth.enabled = true
	vkCookieAuth.header = cookieHeader
	vkCookieAuth.links = normalized
	vkCookieAuth.nextLink = 0
	vkCookieAuth.calls = make(map[int]*vkCookieCallCredentials)
	vkCookieAuth.slots = nil
	vkCookieAuth.seen = make(map[string]bool)
	vkCookieAuth.mu.Unlock()
	return nil
}

func vkCookieAuthEnabled() bool {
	vkCookieAuth.mu.Lock()
	defer vkCookieAuth.mu.Unlock()
	return vkCookieAuth.enabled
}

func vkCookieJoinLinkID(raw string) (string, error) {
	raw = strings.TrimSpace(raw)
	if raw == "" {
		return "", errors.New("empty VK Call link")
	}
	if !strings.Contains(raw, "://") {
		return strings.Trim(raw, "/"), nil
	}
	u, err := url.Parse(raw)
	if err != nil {
		return "", fmt.Errorf("invalid VK Call link: %w", err)
	}
	host := strings.ToLower(u.Hostname())
	if u.Scheme != "https" || !(host == "vk.ru" || strings.HasSuffix(host, ".vk.ru") || host == "vk.com" || strings.HasSuffix(host, ".vk.com")) {
		return "", errors.New("VK Call link must use HTTPS on vk.ru or vk.com")
	}
	path := strings.Trim(u.Path, "/")
	index := strings.LastIndex(path, "join/")
	if index < 0 {
		return "", errors.New("VK Call link must contain /join/")
	}
	id := strings.Trim(path[index+len("join/"):], "/")
	if id == "" {
		return "", errors.New("VK Call link has no call identifier")
	}
	return id, nil
}

func preflightVKCookieAuth(ctx context.Context, requiredSlots int) error {
	vkCookieAuth.mu.Lock()
	defer vkCookieAuth.mu.Unlock()
	if !vkCookieAuth.enabled {
		return errors.New("VK account auth is not configured")
	}
	return ensureVKCookieSlotsLocked(ctx, requiredSlots)
}

func ensureVKCookieSlotsLocked(ctx context.Context, requiredSlots int) error {
	for len(vkCookieAuth.slots) < requiredSlots && vkCookieAuth.nextLink < len(vkCookieAuth.links) {
		linkIndex := vkCookieAuth.nextLink
		vkCookieAuth.nextLink++
		creds, err := mintVKCookieCall(ctx, vkCookieAuth.links[linkIndex], vkCookieAuth.header)
		if err != nil {
			return fmt.Errorf("VK account auth: call link %d: %w", linkIndex+1, err)
		}
		vkCookieAuth.calls[linkIndex] = creds
		before := len(vkCookieAuth.slots)
		for _, address := range creds.addresses {
			if address == "" || vkCookieAuth.seen[address] {
				continue
			}
			vkCookieAuth.seen[address] = true
			vkCookieAuth.slots = append(vkCookieAuth.slots, vkCookieRelaySlot{
				callIndex: linkIndex,
				address: address,
			})
		}
		log.Printf("[JPN_AUTH] VK account link %d returned %d new distinct relay address(es)", linkIndex+1, len(vkCookieAuth.slots)-before)
	}
	if len(vkCookieAuth.slots) < requiredSlots && len(vkCookieAuth.links) > 0 {
		// Diagnostic-only experiment: ask VK for the same Call link again using
		// fresh anonymous sessions. Do not add these credentials to the live slot
		// pool yet: each response has its own username/password and needs a
		// separate credential-cache entry before its relay can safely be used.
		probeSeen := make(map[string]bool, len(vkCookieAuth.seen))
		for address := range vkCookieAuth.seen {
			probeSeen[address] = true
		}
		for attempt := 1; attempt <= 2; attempt++ {
			probeCtx, cancel := context.WithTimeout(ctx, 25*time.Second)
			probed, probeErr := mintVKCookieCall(probeCtx, vkCookieAuth.links[0], vkCookieAuth.header)
			cancel()
			if probeErr != nil {
				log.Printf("[JPN_AUTH_PROBE] same-link attempt=%d failed: %v", attempt, probeErr)
				continue
			}
			newDistinct := 0
			for _, address := range probed.addresses {
				if address == "" || probeSeen[address] {
					continue
				}
				probeSeen[address] = true
				newDistinct++
			}
			log.Printf(
				"[JPN_AUTH_PROBE] same-link attempt=%d returned=%d new_distinct=%d cumulative_distinct=%d",
				attempt, len(probed.addresses), newDistinct, len(probeSeen),
			)
		}
	}
	if len(vkCookieAuth.slots) < requiredSlots {
		return fmt.Errorf(
			"only %d distinct TURN relay(s) were returned by %d call link(s), but %d credential slot(s) are required; see JPN_AUTH_PROBE diagnostics for same-link repeat results",
			len(vkCookieAuth.slots), len(vkCookieAuth.links), requiredSlots,
		)
	}
	return nil
}

func getVkCookieCredsCached(ctx context.Context, streamID int) (string, string, string, error) {
	slotID := getCacheID(streamID)
	vkCookieAuth.mu.Lock()
	defer vkCookieAuth.mu.Unlock()

	if !vkCookieAuth.enabled {
		return "", "", "", errors.New("VK account auth is not configured")
	}
	if err := ensureVKCookieSlotsLocked(ctx, slotID+1); err != nil {
		return "", "", "", err
	}

	slot := vkCookieAuth.slots[slotID]
	creds := vkCookieAuth.calls[slot.callIndex]
	if creds == nil {
		return "", "", "", errors.New("VK account auth: relay credential cache is missing")
	}
	if time.Now().After(creds.expiresAt) {
		refreshed, err := mintVKCookieCall(ctx, vkCookieAuth.links[slot.callIndex], vkCookieAuth.header)
		if err != nil {
			return "", "", "", fmt.Errorf("VK account auth: credential refresh failed: %w", err)
		}
		found := false
		for _, address := range refreshed.addresses {
			if address == slot.address {
				found = true
				break
			}
		}
		if !found {
			return "", "", "", errors.New("VK account auth: VK changed the relay list; reconnect to rebuild relay assignments")
		}
		vkCookieAuth.calls[slot.callIndex] = refreshed
		creds = refreshed
	}
	if isDebug {
		log.Printf("[JPN_AUTH] stream=%d credential-slot=%d relay=%s", streamID, slotID, slot.address)
	}
	return creds.username, creds.password, slot.address, nil
}

func mintVKCookieCall(ctx context.Context, linkID, cookieHeader string) (*vkCookieCallCredentials, error) {
	client, err := tlsclient.NewHttpClient(
		tlsclient.NewNoopLogger(),
		tlsclient.WithTimeoutSeconds(20),
		tlsclient.WithClientProfile(profiles.Chrome_146),
		tlsclient.WithDialer(getCustomNetDialer()),
	)
	if err != nil {
		return nil, fmt.Errorf("initialize VK HTTP client: %w", err)
	}
	userAgent := "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Safari/537.36"

	doForm := func(endpoint string, form url.Values, bearer string) (map[string]interface{}, error) {
		req, err := fhttp.NewRequestWithContext(ctx, "POST", endpoint, strings.NewReader(form.Encode()))
		if err != nil {
			return nil, err
		}
		req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
		req.Header.Set("User-Agent", userAgent)
		req.Header.Set("Accept", "*/*")
		req.Header.Set("Origin", "https://"+vkCookieHost)
		req.Header.Set("Referer", "https://"+vkCookieHost+"/")
		req.Header.Set("Cookie", cookieHeader)
		if bearer != "" {
			req.Header.Set("Authorization", "Bearer "+bearer)
		}
		resp, err := client.Do(req)
		if err != nil {
			return nil, err
		}
		defer resp.Body.Close()
		body, err := io.ReadAll(resp.Body)
		if err != nil {
			return nil, err
		}
		var decoded map[string]interface{}
		if err := json.Unmarshal(body, &decoded); err != nil {
			return nil, fmt.Errorf("VK returned an invalid response (HTTP %d)", resp.StatusCode)
		}
		if resp.StatusCode < 200 || resp.StatusCode >= 300 {
			return nil, fmt.Errorf("VK HTTP status %d", resp.StatusCode)
		}
		return decoded, nil
	}

	webResp, err := doForm("https://login."+vkCookieHost+"/?act=web_token",
		url.Values{"version": {"1"}, "app_id": {vkCookieWebAppID}}, "")
	if err != nil {
		return nil, fmt.Errorf("web_token: %w", err)
	}
	vkToken, _ := vkCookieResponseString(webResp, "data", "access_token")
	if vkToken == "" {
		return nil, errors.New("VK rejected the saved session (web access token was not issued); sign in again")
	}

	settingsResp, err := doForm("https://api."+vkCookieHost+"/method/calls.getSettings",
		url.Values{"v": {vkCookieAPIVersion}}, vkToken)
	if err != nil {
		return nil, fmt.Errorf("calls.getSettings: %w", err)
	}
	if apiErr := vkCookieAPIError(settingsResp); apiErr != "" {
		return nil, fmt.Errorf("calls.getSettings: %s", apiErr)
	}
	appKey, _ := vkCookieResponseString(settingsResp, "response", "settings", "public_key")
	if appKey == "" {
		appKey, _ = vkCookieResponseString(settingsResp, "response", "public_key")
	}
	if appKey == "" {
		appKey = vkCookieDefaultOKAppKey
	}

	callTokenResp, err := doForm("https://api."+vkCookieHost+"/method/messages.getCallToken",
		url.Values{"v": {vkCookieAPIVersion}, "env": {"production"}}, vkToken)
	if err != nil {
		return nil, fmt.Errorf("messages.getCallToken: %w", err)
	}
	if apiErr := vkCookieAPIError(callTokenResp); apiErr != "" {
		return nil, fmt.Errorf("messages.getCallToken: %s", apiErr)
	}
	authToken, err := vkCookieResponseString(callTokenResp, "response", "token")
	if err != nil {
		return nil, fmt.Errorf("messages.getCallToken: %w", err)
	}
	apiBaseURL, err := vkCookieResponseString(callTokenResp, "response", "api_base_url")
	if err != nil {
		return nil, fmt.Errorf("messages.getCallToken: %w", err)
	}
	apiBaseURL = strings.TrimRight(apiBaseURL, "/")
	if !strings.HasSuffix(apiBaseURL, "/fb.do") {
		apiBaseURL += "/fb.do"
	}

	sessionData, _ := json.Marshal(map[string]interface{}{
		"version": 3,
		"device_id": uuid.New().String(),
		"client_version": vkCookieAppVersion,
		"client_type": "SDK_JS",
		"auth_token": authToken,
	})
	loginResp, err := doForm(apiBaseURL, url.Values{
		"method": {"auth.anonymLogin"},
		"application_key": {appKey},
		"format": {"JSON"},
		"session_data": {string(sessionData)},
	}, "")
	if err != nil {
		return nil, fmt.Errorf("OK session login: %w", err)
	}
	if okErr := vkCookieOKError(loginResp); okErr != "" {
		return nil, fmt.Errorf("OK session login: %s", okErr)
	}
	sessionKey, err := vkCookieResponseString(loginResp, "session_key")
	if err != nil {
		return nil, fmt.Errorf("OK session login: %w", err)
	}

	joinResp, err := doForm(apiBaseURL, url.Values{
		"method": {"vchat.joinConversationByLink"},
		"session_key": {sessionKey},
		"application_key": {appKey},
		"format": {"JSON"},
		"joinLink": {linkID},
		"isVideo": {"false"},
		"isAudio": {"false"},
		"protocolVersion": {"5"},
		"capabilities": {"2F7F"},
	}, "")
	if err != nil {
		return nil, fmt.Errorf("joinConversationByLink: %w", err)
	}
	if okErr := vkCookieOKError(joinResp); okErr != "" {
		return nil, fmt.Errorf("joinConversationByLink: %s", okErr)
	}
	username, err := vkCookieResponseString(joinResp, "turn_server", "username")
	if err != nil {
		return nil, fmt.Errorf("joinConversationByLink: missing TURN username")
	}
	password, err := vkCookieResponseString(joinResp, "turn_server", "credential")
	if err != nil {
		return nil, fmt.Errorf("joinConversationByLink: missing TURN credential")
	}
	addresses := vkCookieTURNAddresses(joinResp)
	if len(addresses) == 0 {
		return nil, errors.New("joinConversationByLink: VK returned no TURN relay addresses")
	}
	return &vkCookieCallCredentials{
		username: username,
		password: password,
		addresses: addresses,
		expiresAt: vkCookieCredentialExpiry(username),
	}, nil
}


func vkCookieCredentialExpiry(username string) time.Time {
	index := strings.IndexByte(username, ':')
	if index > 0 {
		if timestamp, err := strconv.ParseInt(username[:index], 10, 64); err == nil {
			return time.Unix(timestamp, 0).Add(-cacheSafetyMargin)
		}
	}
	return time.Now().Add(credentialLifetime - cacheSafetyMargin)
}

func vkCookieResponseString(response map[string]interface{}, path ...string) (string, error) {
	var current interface{} = response
	for _, key := range path {
		object, ok := current.(map[string]interface{})
		if !ok {
			return "", fmt.Errorf("missing %s in VK response", key)
		}
		current = object[key]
	}
	value, ok := current.(string)
	if !ok || value == "" {
		return "", fmt.Errorf("missing %s in VK response", strings.Join(path, "."))
	}
	return value, nil
}

func vkCookieAPIError(response map[string]interface{}) string {
	object, ok := response["error"].(map[string]interface{})
	if !ok {
		return ""
	}
	code, _ := object["error_code"].(float64)
	message, _ := object["error_msg"].(string)
	if code == 0 && message == "" {
		return ""
	}
	return fmt.Sprintf("VK API error %.0f: %s", code, message)
}

func vkCookieOKError(response map[string]interface{}) string {
	code, ok := response["error_code"].(float64)
	if !ok || code == 0 {
		return ""
	}
	message, _ := response["error_msg"].(string)
	return fmt.Sprintf("OK API error %.0f: %s", code, message)
}

func vkCookieTURNAddresses(response map[string]interface{}) []string {
	server, ok := response["turn_server"].(map[string]interface{})
	if !ok {
		return nil
	}
	urls, ok := server["urls"].([]interface{})
	if !ok {
		return nil
	}
	seen := make(map[string]bool)
	var addresses []string
	for _, item := range urls {
		raw, ok := item.(string)
		if !ok {
			continue
		}
		address := strings.Split(raw, "?")[0]
		address = strings.TrimPrefix(strings.TrimPrefix(address, "turn:"), "turns:")
		address = strings.TrimSpace(address)
		if address != "" && !seen[address] {
			seen[address] = true
			addresses = append(addresses, address)
		}
	}
	return addresses
}
