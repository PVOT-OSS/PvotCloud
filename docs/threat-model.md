<!--
SPDX-FileCopyrightText: 2026 Anurag Singh <anuragsingh2313@gmail.com>
SPDX-License-Identifier: AGPL-3.0-or-later
-->

# Pvot Cloud threat model

This document describes what Pvot Cloud protects, who it protects it from, and where the
protection ends. It covers the Android app, the backup engine and the backup SDK in this
repository. It does not cover Android itself, the user's cloud provider, or the recovery tools on
a computer.

## What is protected

- **Backup contents:** photos, videos, contacts, calendars, files, databases, preferences and
  app data, including any sign-ins an app chooses to export through the SDK.
- **The recovery phrase:** the 12-word phrase that unlocks every backup in a repository.
- **Cloud account credentials:** the app password issued by a cloud provider, or the password the
  user types for a server that has no browser sign-in.
- **Consent records:** which apps the user allowed to be backed up, which provider certificates
  were pinned, and which apps may restore their own data.

## Trust boundaries and assumptions

- The phone's Android system and keystore are trusted. A compromised operating system, a rooted
  phone or a keystore bypass is outside this model.
- The user's screen lock is the gate on the phone. Someone holding an unlocked phone can use the
  app as the user can.
- Local storage, SD cards and USB drives are untrusted until opened with the recovery phrase.
- Cloud providers, WebDAV servers and the network between the phone and the server are untrusted.
- Other apps on the phone are untrusted unless the user has approved them through the SDK.
- The user keeps the recovery phrase private and keeps a copy away from the phone.

## How the main controls work

### Backups and the recovery phrase

Pvot Cloud writes a restic repository format v2: scrypt key derivation, AES-256-CTR with
Poly1305-AES, content-defined chunking, authenticated pack headers and zstd compression. The
repository password is a 12-word BIP39 recovery phrase with 128 bits of entropy (ADR 0002 and
ADR 0004).

On the phone the phrase is stored encrypted with an AES-256-GCM key held by the Android Keystore,
in no-backup storage. It is not written in plain text and it is not included in Android's device
backup. The phrase is shown only when the user sets up or checks the backup, and those screens are
marked secure so they do not appear in screenshots or the recent-apps preview (ADR 0004).

The backup folder contains only encrypted repository files. Without the phrase, a copy of the
repository is not readable, including by the cloud provider or by someone who steals the drive.

### Cloud accounts

Pvot Cloud connects only to the server address the user enters, over HTTPS. Nextcloud, ownCloud
and Murena use Login Flow v2, so the app never receives the account's main password; it keeps the
issued app password and revokes it on sign-out. Plain WebDAV servers with no browser flow need a
password typed into the app. Account secrets are encrypted under a separate Android Keystore key
and stored in no-backup storage.

Cloud account data shown in the app is read from the user's server. Turning on Photos uploads
photos and videos as ordinary plaintext files to the account's Photos folder; those copies are
not part of the encrypted backup, and the provider can read them. This is documented in the
privacy policy and is excluded from the encrypted backup while Photos is on.

### The backup SDK

Apps that embed the SDK export their data through a Binder service. The agent checks the caller's
signing certificate on every call. A provider is accepted when the app pins its certificate or
when the user approves it in a dialog shown inside the app; the provider records the app's
package and certificate and restores only to the same package and certificate (ADR 0007).

The SDK's exported services are deliberately exported without a Binder permission because any
app may be a client. They rely on the per-call certificate check, not on the package name alone.
Until a release certificate is pinned in the library, each app's provider needs the user's
approval. Clearing an app's data clears its approval, so a restore asks again.

## Threats and mitigations

### Loss or theft of storage or a cloud repository

An attacker with the files still has only ciphertext. The recovery phrase is not stored in the
repository, and the key file's scrypt parameters make each password guess expensive. The phrase's
128 bits make an offline search infeasible. The username or account identifier on a cloud
repository may still reveal that a backup exists and roughly how often it changes.

### Theft of the phone while unlocked, or a compromised app sandbox

An attacker with the unlocked phone can open Pvot Cloud and use the stored phrase to restore or
inspect backups, just as the user can. The screen lock, Android's app sandbox and the Keystore are
what stop an attacker without the unlocked phone from reading the phrase or account secrets. A
backup left in a public place or on a shared computer is exposed until the user deletes it.

### Compromised or hostile cloud provider

The provider sees ciphertext, file sizes, timestamps, snapshot counts and the account's own
metadata. It cannot read backup contents without the recovery phrase. A malicious provider can
delete or withhold backups, which is a denial of service, not a confidentiality break. For Photos
the provider can read the uploaded files because those are normal unencrypted files.

The provider also sees the requests the app makes for account details, storage figures and
service summaries. A malicious server can lie about those figures or return malformed XML or JSON.
Pvot Cloud parses server responses defensively and only accepts HTTPS server addresses; backup
contents are encrypted on the phone before they are sent to the account's storage.

### Network attacker

All server connections use HTTPS. An attacker on the network can see which server is contacted and
traffic sizes, and can block or modify traffic, but cannot read or alter a properly authenticated
TLS session. Certificate pinning is not used, so a trusted certificate authority or a compromised
server certificate can impersonate a provider to the app. Backup repositories written through a
cloud destination are still encrypted before upload, so even that impersonation does not expose
the backup contents.

### Someone holding a stolen backup repository

A repository is treated as untrusted input. Decryption authenticates the key file, pack headers
and chunk contents, and integrity checks reject corrupted or substituted data. A malicious
repository can still make the app spend time and storage, and restoring from it needs the user's
approval and the right recovery phrase. The check command verifies repository structure and
chunk hashes; it does not prove that the contents are the data the user originally backed up.

### A hostile app using the SDK

A hostile app can call the SDK's exported services. The services return no app data without the
user's approval and the caller's certificate check. A hostile app cannot impersonate another
package to the provider because the provider records the app's signing certificate and restores
only to the same package and certificate. A provider that asks the user for trust must show its
own identity in the app's dialog; the user should decline unexpected requests.

### Account password theft

The app password or WebDAV password is encrypted with a Keystore key and excluded from Android
backup. The provider can revoke an app password from its website, and signing out of Pvot Cloud
revokes it where the provider supports revocation. A password typed for a plain WebDAV server
may be the user's main password if the server has no app passwords; a malicious server can read
it during sign-in, so users should use an app password where possible.

## Out of scope and residual risks

- Android or Keystore compromise, malware with root access, and a compromised app signing key.
- A lost recovery phrase cannot be reset or escrowed by Pvot Cloud; losing it loses the backup.
- A cloud provider can delete, retain or inspect unencrypted Photos uploads and can keep metadata
  about backup uploads.
- Deleting app data or signing out cannot guarantee secure erasure from flash storage or from a
  provider's copies.
- Restoring a backup can write files that the receiving app later opens; the security of those
  files after restore is the receiving app's responsibility.
- The restic-compatible repository format is maintained outside this project. A future format
  change or a bug in a third-party restic client is outside the app's threat model.

## Review triggers

This model should be revisited when Pvot Cloud adds a network destination beyond the signed-in
account, turns on two-way sync, adds another backup feature that uploads plaintext, changes the
key storage or introduces a stable signing certificate for one of the SDK apps.
