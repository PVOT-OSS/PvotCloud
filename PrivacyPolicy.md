<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Privacy Policy — Pvot Cloud

_Effective 25 December 2026_

Pvot Cloud (package `org.prauga.cloud`) is an app published by Saalim Quadri for PVOT-OSS. This
policy explains what the app does with your data.

**In short: the app has no ads, no analytics and no tracking, and no account of its own. It copies
your backups only to the folder or drive you choose, encrypted with a recovery phrase that only you
hold. If you sign in to a cloud account of yours, the app talks only to that account's server.**

## What the app stores

- On your phone: the folder you chose, which kinds of data to back up, when the last backup ran
  and how many items it saved. Your recovery phrase is stored encrypted with a key kept in the
  phone's secure hardware (Android Keystore) and is never written anywhere in plain text.
- In the folder you chose: an encrypted backup in the open restic format. Without your recovery
  phrase nobody, including us, can read it.
  Once a week the app keeps the last 3 backups and one a day for a week, a week for a month and a
  month for a year, and deletes the rest, unless another phone also uses the same backup.

## Cloud accounts

You can sign in to a cloud account you already have, such as Murena Workspace or another Nextcloud
or ownCloud server. You sign in on your server's own page in a browser tab, so Pvot Cloud never sees
your password. The server gives Pvot Cloud an app password of its own, which you can remove from
your account's security settings at any time; signing out in Pvot Cloud removes it too.

Some servers, such as plain WebDAV servers, have no sign-in page. For those you type your user name
and password into Pvot Cloud, which checks them with that server and keeps the password encrypted on
your phone in the same way. Where your server offers app passwords, use one instead.

Pvot Cloud then asks that server for your name, email address and how much storage your account
uses and has left, and for counts of what it keeps (such as photos, documents, contacts, events,
tasks and notes), and shows them on your phone. It sends nothing from your phone to the server
other than these requests, and contacts no other server. The server address, your login name, your
name, email address and storage figures are kept on your phone. The app password is stored
encrypted with a key kept in the phone's secure hardware (Android Keystore) and is excluded from
Android's device backup.

Signed-in accounts also appear under your phone's account settings with your email address, so
you can see and remove them there; removing one signs it out of Pvot Cloud. The app password is
not stored there.

If you turn on **Photos** for an account, Pvot Cloud uploads your photos and videos to a Photos
folder in that account as ordinary files, so you can see them in your provider's apps and website.
These copies are **not** encrypted by Pvot Cloud: your provider can read them, as with any file you
store there. While Photos is on, photos and videos are left out of the encrypted backup. Pvot Cloud
never deletes or changes files on the server; turning Photos off only stops new uploads.

Your cloud provider's own privacy policy covers what it does with your account.

## Permissions

- **Network access** (`INTERNET`): to reach the servers of the cloud accounts you sign in to. A
  backup kept in a cloud account is encrypted on the phone before it is sent.

- **Photos and videos** (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`,
  or `READ_EXTERNAL_STORAGE` on Android 12 and older): to back up your photos and videos. If you
  allow only some photos, only those are backed up.
- **Photo location** (`ACCESS_MEDIA_LOCATION`): to copy photos with the location they were taken at
  intact, so a restored photo is identical to the original.
- **Contacts** (`READ_CONTACTS`): to back up your contacts, if you choose Contacts. They are saved
  in the encrypted backup as a vCard file. The app never changes your contacts; restoring hands the
  file to your contacts app, which imports it.
- **Calendar** (`READ_CALENDAR`): to back up your calendars, if you choose Calendars. They are
  saved in the encrypted backup as iCalendar files. The app never changes your calendars;
  restoring hands a file to your calendar app, which imports it.
- **Notifications** (`POST_NOTIFICATIONS`): to show a backup's progress.
- **Foreground service** (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`): to keep a backup
  running when you leave the app.

The backup location and any folders you add to the backup are shared with the app through
Android's folder picker; the app cannot see other folders, and it only reads the folders you add.

## Other apps' data

Apps can add the open Pvot Cloud SDK so their data can be backed up. Pvot Cloud lists those apps,
and backs one up only after you turn it on and the app itself asks you to allow it. An app's data,
including any saved sign-ins it chooses to export, goes into the same encrypted backup as the rest
of your data and is restored only to the same app signed by the same developer. Pvot Cloud keeps
the list of apps you turned on and the result of each app's last backup on your phone. Turning an
app off stops future backups of it; the app can also withdraw its permission.

## Backups

Your recovery phrase is excluded from Android's own device backup. The app's settings may be
included in your device backup and in a transfer to a new device.

## Changes

Changes to this policy are published with the app's source and take effect with the release that
ships them.

## Contact

Open an issue at <https://github.com/PVOT-OSS/PvotCloud/issues>.
