<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: AGPL-3.0-or-later
-->

# ADR: Sign In to Cloud Accounts in Version 1

- Issue: none
- Status: **Accepted**
- Date: 2026-12-16
- Supersedes: 0003

## Context

On 2026-12-16 the maintainer asked for version 1 to sign in to the user's cloud account and show
what it holds: storage used and free, and a summary of each service such as files, photos,
contacts, calendars, tasks and notes. Murena Workspace is the first account in use, but the app
has to work with any provider: Nextcloud and its hosted offerings, ownCloud, plain WebDAV servers
and others added later. ADR 0003 kept version 1 without network access, which this request
cannot meet.

## Decision

- The app holds the `INTERNET` permission. It talks only to the servers of accounts the user adds,
  over HTTPS. Backups stay local until a cloud destination is decided on its own.
- Providers sit behind one provider-neutral model (`:providers`): an account is a server address, a
  login name and a secret, plus the provider kind found by probing the server. Each provider
  reports a storage quota and the services it can summarise; screens never name a provider.
- Sign-in never asks for the account's main password when the provider has a browser flow.
  Nextcloud and its hosted offerings use Login Flow v2, which returns an app password the user can
  revoke on the server; signing out revokes it.
- Secrets are encrypted with a key in the Android Keystore and kept out of device backups. They
  never reach logs or the UI.
- The first release summarises an account's data read-only. Turning a service's sync on or off is
  later work.
- Mail size is not shown when the mail server needs the main password.

## Outcomes

### Positive Outcomes

- One sign-in and one storage view for any supported provider.
- A user who signs in with a browser flow never types the main password into the app.

### Negative Outcomes

- The Play data-safety form and the privacy policy now describe network use.
- Every provider brings server quirks that need their own tests.
