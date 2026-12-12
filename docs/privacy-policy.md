# Privacy Policy / Политика конфиденциальности

**Application:** JPN XDRIVE  
**Project:** JPN (non-commercial private project)  
**Last updated:** December 12, 2026

This document describes the use of Google Drive by JPN XDRIVE as a storage transport for the XDRIVE protocol.

Этот документ описывает использование Google Drive приложением JPN XDRIVE в качестве файлового транспорта для протокола XDRIVE.

---

# English

## 1. About the application

JPN XDRIVE is a component of the non-commercial JPN project. It uses the Google Drive API to exchange transport data between XDRIVE endpoints configured by the user.

## 2. Google Drive permissions

When a user authorizes JPN XDRIVE through Google OAuth, the application requests this permission:

`https://www.googleapis.com/auth/drive`

This is a broad permission that technically allows the application to access files and folders throughout the authorized Google Drive account.

JPN XDRIVE is intended to operate within a dedicated Google Drive folder. Users are strongly advised to use a separate Google account containing no personal files and to create a folder exclusively for XDRIVE.

## 3. How data is used

The Google Drive API is used to create, read, list, update, and delete files required for XDRIVE transport operations.

Google Drive access is not used by the JPN project for advertising or profiling.

## 4. Credentials and security

The XDRIVE configuration uses Google OAuth credentials, including a Client ID, Client Secret, and Refresh Token, to authenticate with Google.

These credentials must be kept private. Anyone who obtains valid credentials may be able to access the authorized Google Drive account within the permissions granted to the application.

Do not publish OAuth credentials in source code, public repositories, screenshots, or messages.

## 5. Data sharing and service providers

Google processes data stored in Google Drive under Google's own privacy policy and terms.

Data exchanged through XDRIVE is handled by the endpoints configured by the user. The operators of those endpoints may be able to access data necessary to operate the service.

The JPN project does not sell Google Drive data.

## 6. Revoking access and deleting data

A user can revoke the application's Google account access through their Google Account security settings. The user can also remove the OAuth credentials from the XDRIVE configuration and delete the dedicated XDRIVE folder and its contents from Google Drive.

Files created during transport operation may be created, updated, or deleted according to the XDRIVE implementation and configuration.

## 7. Changes to this policy

This policy may be updated if JPN XDRIVE functionality or its data handling changes. The current version is published in the JPN repository.

## 8. Contact

For questions about this policy, please use the project's GitHub repository:

https://github.com/Dzhimi/JPN

---

# Русский

## 1. О приложении

JPN XDRIVE — компонент некоммерческого проекта JPN. Он использует Google Drive API для обмена транспортными данными между настроенными пользователем узлами XDRIVE.

## 2. Разрешения Google Drive

При авторизации JPN XDRIVE через Google OAuth приложение запрашивает следующее разрешение:

`https://www.googleapis.com/auth/drive`

Это широкое разрешение, которое технически позволяет приложению получать доступ к файлам и папкам во всём авторизованном аккаунте Google Drive.

JPN XDRIVE предназначен для работы в отдельной папке Google Drive. Настоятельно рекомендуется использовать отдельный аккаунт Google, не содержащий личных файлов, и создать папку исключительно для XDRIVE.

## 3. Использование данных

Google Drive API используется для создания, чтения, получения списка, обновления и удаления файлов, необходимых для работы транспорта XDRIVE.

Проект JPN не использует доступ к Google Drive для рекламы или профилирования.

## 4. Учётные данные и безопасность

Для авторизации в Google конфигурация XDRIVE использует OAuth-учётные данные, включая Client ID, Client Secret и Refresh Token.

Эти данные необходимо хранить в секрете. Любое лицо, получившее действительные учётные данные, потенциально может получить доступ к авторизованному аккаунту Google Drive в пределах предоставленных приложению разрешений.

Не публикуйте OAuth-учётные данные в исходном коде, открытых репозиториях, на скриншотах или в сообщениях.

## 5. Передача данных и сторонние сервисы

Google обрабатывает данные, хранящиеся в Google Drive, в соответствии со своей политикой конфиденциальности и условиями использования.

Данные, передаваемые через XDRIVE, обрабатываются узлами, настроенными пользователем. Операторы этих узлов могут иметь доступ к данным, необходимым для работы сервиса.

Проект JPN не продаёт данные Google Drive.

## 6. Отзыв доступа и удаление данных

Пользователь может отозвать доступ приложения в настройках безопасности своего аккаунта Google. Также пользователь может удалить OAuth-учётные данные из конфигурации XDRIVE и удалить выделенную папку XDRIVE вместе с её содержимым из Google Drive.

Файлы, создаваемые во время работы транспорта, могут создаваться, обновляться или удаляться в соответствии с реализацией и конфигурацией XDRIVE.

## 7. Изменения политики

Политика может обновляться при изменении функциональности JPN XDRIVE или способов обработки данных. Актуальная версия публикуется в репозитории JPN.

## 8. Контакты

По вопросам, связанным с данной политикой, можно обратиться через репозиторий проекта на GitHub:

https://github.com/Dzhimi/JPN
