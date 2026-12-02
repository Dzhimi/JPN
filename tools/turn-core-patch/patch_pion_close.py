#!/usr/bin/env python3
"""Patch Pion TURN v5.0.3 so allocation shutdown waits briefly for server confirmation."""

from pathlib import Path
import stat
import subprocess
import sys


def replace_once(source: str, old: str, new: str, label: str) -> str:
    count = source.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected exactly one match, found {count}")
    return source.replace(old, new, 1)


def write(path: Path, source: str) -> None:
    path.chmod(path.stat().st_mode | stat.S_IWUSR)
    path.write_text(source, encoding="utf-8")


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_pion_close.py /path/to/pion/turn/v5.0.3")

    root = Path(sys.argv[1]).resolve()
    transaction_path = root / "internal/client/transaction.go"
    client_interface_path = root / "internal/client/client.go"
    allocation_path = root / "internal/client/allocation.go"
    udp_path = root / "internal/client/udp_conn.go"
    public_client_path = root / "client.go"

    for path in (transaction_path, client_interface_path, allocation_path, udp_path, public_client_path):
        if not path.is_file():
            raise SystemExit(f"expected Pion TURN v5.0.3 source file not found: {path}")

    source = transaction_path.read_text(encoding="utf-8")
    source = replace_once(
        source,
        'import (\n\t"net"\n\t"sync"\n\t"time"\n',
        'import (\n\t"fmt"\n\t"net"\n\t"sync"\n\t"time"\n',
        "add transaction timeout formatting import",
    )
    source = replace_once(
        source,
        'resultCh = make(chan TransactionResult)',
        'resultCh = make(chan TransactionResult, 1)',
        "buffer transaction result channel",
    )
    source = replace_once(
        source,
        'func (t *Transaction) WriteResult(res TransactionResult) bool {\n'
        '\tif t.resultCh == nil {\n'
        '\t\treturn false\n'
        '\t}\n'
        '\n'
        '\tt.resultCh <- res\n'
        '\\n'
        '\treturn true\n'
        '}\n',
        'func (t *Transaction) WriteResult(res TransactionResult) bool {\n'
        '\tif t.resultCh == nil {\n'
        '\t\treturn false\n'
        '\t}\n'
        '\n'
        '\tselect {\n'
        '\tcase t.resultCh <- res:\n'
        '\t\treturn true\n'
        '\tdefault:\n'
        '\t\treturn false\n'
        '\t}\n'
        '}\n'
        '\n'
        '// WaitForResultTimeout waits for a transaction result up to the supplied timeout.\n'
        'func (t *Transaction) WaitForResultTimeout(timeout time.Duration) TransactionResult {\n'
        '\ttimer := time.NewTimer(timeout)\n'
        '\tdefer timer.Stop()\n'
        '\tselect {\n'
        '\tcase result, ok := <-t.resultCh:\n'
        '\t\tif !ok {\n'
        '\t\t\tresult.Err = errTransactionClosed\n'
        '\t\t}\n'
        '\t\treturn result\n'
        '\tcase <-timer.C:\n'
        '\t\treturn TransactionResult{Err: fmt.Errorf("transaction timed out after %s", timeout)}\n'
        '\t}\n'
        '}\n'
        '\n'
        '// TryReadResult retrieves a result that raced with the timeout.\n'
        'func (t *Transaction) TryReadResult() (TransactionResult, bool) {\n'
        '\tselect {\n'
        '\tcase result, ok := <-t.resultCh:\n'
        '\t\tif !ok {\n'
        '\t\t\tresult.Err = errTransactionClosed\n'
        '\t\t}\n'
        '\t\treturn result, true\n'
        '\tdefault:\n'
        '\t\treturn TransactionResult{}, false\n'
        '\t}\n'
        '}\n',
        "add bounded transaction result wait",
    )
    write(transaction_path, source)

    source = client_interface_path.read_text(encoding="utf-8")
    source = replace_once(
        source,
        '\tPerformTransaction(msg *stun.Message, to net.Addr, dontWait bool) (TransactionResult, error)\n',
        '\tPerformTransaction(msg *stun.Message, to net.Addr, dontWait bool) (TransactionResult, error)\n'
        '\tPerformTransactionWithTimeout(msg *stun.Message, to net.Addr, timeout time.Duration) (TransactionResult, error)\n',
        "extend internal TURN client interface",
    )
    source = replace_once(
        source,
        '\t"net"\n\n\t"github.com/pion/stun/v3"',
        '\t"net"\n\t"time"\n\n\t"github.com/pion/stun/v3"',
        "add time import to internal TURN client interface",
    )
    write(client_interface_path, source)

    source = public_client_path.read_text(encoding="utf-8")
    marker = '// OnDeallocated is called when de-allocation of relay address has been complete.\n'
    method = (
        '// PerformTransactionWithTimeout sends a STUN transaction and bounds how long it waits for a response.\n'
        'func (c *Client) PerformTransactionWithTimeout(msg *stun.Message, to net.Addr, timeout time.Duration) (client.TransactionResult, error) {\n'
        '\ttrKey := b64.StdEncoding.EncodeToString(msg.TransactionID[:])\n'
        '\traw := make([]byte, len(msg.Raw))\n'
        '\tcopy(raw, msg.Raw)\n'
        '\ttr := client.NewTransaction(&client.TransactionConfig{\n'
        '\t\tKey: trKey, Raw: raw, To: to, Interval: c.rto,\n'
        '\t})\n'
        '\tc.trMap.Insert(trKey, tr)\n'
        '\tif _, err := c.conn.WriteTo(tr.Raw, to); err != nil {\n'
        '\t\tc.trMap.Delete(trKey)\n'
        '\t\treturn client.TransactionResult{}, err\n'
        '\t}\n'
        '\ttr.StartRtxTimer(c.onRtxTimeout)\n'
        '\tresult := tr.WaitForResultTimeout(timeout)\n'
        '\tif result.Err != nil {\n'
        '\t\tc.mutexTrMap.Lock()\n'
        '\t\tc.trMap.Delete(trKey)\n'
        '\t\tc.mutexTrMap.Unlock()\n'
        '\t\ttr.StopRtxTimer()\n'
        '\t\tif lateResult, ok := tr.TryReadResult(); ok {\n'
        '\t\t\treturn lateResult, lateResult.Err\n'
        '\t\t}\n'
        '\t\treturn result, result.Err\n'
        '\t}\n'
        '\treturn result, nil\n'
        '}\n\n'
    )
    source = replace_once(source, marker, method + marker, "add bounded STUN transaction method")
    write(public_client_path, source)

    source = allocation_path.read_text(encoding="utf-8")
    marker = 'func (a *allocation) refreshPermissions() error {\n'
    method = (
        '// refreshAllocationWithTimeout explicitly releases an allocation and waits briefly for the server response.\n'
        'func (a *allocation) refreshAllocationWithTimeout(lifetime, timeout time.Duration) error {\n'
        '\tmsg, err := stun.Build(\n'
        '\t\tstun.TransactionID,\n'
        '\t\tstun.NewType(stun.MethodRefresh, stun.ClassRequest),\n'
        '\t\tproto.Lifetime{Duration: lifetime},\n'
        '\t\ta.username,\n'
        '\t\ta.realm,\n'
        '\t\ta.nonce(),\n'
        '\t\ta.integrity,\n'
        '\t\tstun.Fingerprint,\n'
        '\t)\n'
        '\tif err != nil {\n'
        '\t\treturn fmt.Errorf("%w: %s", errFailedToBuildRefreshRequest, err.Error())\n'
        '\t}\n'
        '\ttrRes, err := a.client.PerformTransactionWithTimeout(msg, a.serverAddr, timeout)\n'
        '\tif err != nil {\n'
        '\t\treturn fmt.Errorf("%w: %s", errFailedToRefreshAllocation, err.Error())\n'
        '\t}\n'
        '\tres := trRes.Msg\n'
        '\tif res.Type.Class == stun.ClassErrorResponse {\n'
        '\t\tvar code stun.ErrorCodeAttribute\n'
        '\t\tif err = code.GetFrom(res); err == nil {\n'
        '\t\t\tif code.Code == stun.CodeStaleNonce {\n'
        '\t\t\t\ta.setNonceFromMsg(res)\n'
        '\t\t\t\treturn errTryAgain\n'
        '\t\t\t}\n'
        '\t\t\treturn err\n'
        '\t\t}\n'
        '\t\treturn fmt.Errorf("%s", res.Type)\n'
        '\t}\n'
        '\tvar updatedLifetime proto.Lifetime\n'
        '\tif err := updatedLifetime.GetFrom(res); err != nil {\n'
        '\t\treturn fmt.Errorf("%w: %s", errFailedToGetLifetime, err.Error())\n'
        '\t}\n'
        '\ta.setLifetime(updatedLifetime.Duration)\n'
        '\treturn nil\n'
        '}\n\n'
    )
    source = replace_once(source, marker, method + marker, "add bounded allocation release request")
    write(allocation_path, source)

    source = udp_path.read_text(encoding="utf-8")
    source = replace_once(
        source,
        '\treturn c.refreshAllocation(0, true /* dontWait=true */)\n',
        '\t// Wait for the TURN server to acknowledge deallocation before the transport is closed.\n'
        '\tvar err error\n'
        '\tfor attempt := 0; attempt < 3; attempt++ {\n'
        '\t\terr = c.refreshAllocationWithTimeout(0, 1500*time.Millisecond)\n'
        '\t\tif !errors.Is(err, errTryAgain) {\n'
        '\t\t\tbreak\n'
        '\t\t}\n'
        '\t}\n'
        '\treturn err\n',
        "wait for TURN server allocation release confirmation",
    )
    write(udp_path, source)

    subprocess.run(["gofmt", "-w", str(transaction_path), str(client_interface_path),
                    str(allocation_path), str(udp_path), str(public_client_path)], check=True)
    print("Patched Pion TURN Close: Refresh(Lifetime=0) now waits up to 1.5s per attempt for server confirmation.")


if __name__ == "__main__":
    main()
