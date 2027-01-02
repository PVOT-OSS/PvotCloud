<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Pvot Cloud

Pvot Cloud is an open source app that backs up your phone to storage you choose, encrypted before it
leaves: a folder, an SD card, a USB drive, or your own Murena Workspace, Nextcloud or ownCloud
account.

Not in a store yet. To try it, [build it](#build) yourself.

<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Home, with the last backup and what is in it" width="230">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Restoring from a backup" width="230">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Backing up every day while charging" width="230">
</p>

## Features

- Photos, videos, contacts, calendars and any folders you choose
- Apps that use the Pvot Cloud SDK, with their data
- Once a day while the phone charges, or only when you ask
- Copies only what changed, and thins out older backups
- Restore files, contacts and calendars, or everything onto a new phone
- The open [restic](https://restic.net) format: check and [restore on a
  computer](docs/restore-on-a-computer.md) with your 12-word recovery phrase

Requires Android 8.1 or newer.

## Privacy

Pvot Cloud has no account of its own and talks only to the storage you choose. See the [privacy
policy](PrivacyPolicy.md).

## For developers

Apps can add their own data and sign-ins to the backup with the
[Pvot Cloud SDK](https://pvot-oss.github.io/developer/cloud/).

## Build

```sh
git clone --recurse-submodules https://github.com/PVOT-OSS/PvotCloud
cd PvotCloud
./gradlew assembleDebug
```

You need JDK 21 and the Android SDK.

## Chat

You can chat with the community on [Discord](https://discord.gg/mkYWaJhV6U).

## Reporting bugs

Open an [issue](https://github.com/PVOT-OSS/PvotCloud/issues) with:

- Steps to reproduce it
- What you did, and what happened
- Pvot Cloud version
- Device / OS information

Leave out anything private.

## Contributing

Contributions welcome! Please see the [contributing guide](https://pvot-oss.github.io/contribute/guide/), and
sign off your commits (`git commit -s`).

## Contact

Pvot Cloud is developed and maintained by [Saalim Quadri](https://github.com/danascape).

## License

AGPL-3.0-or-later, see [LICENSE.md](LICENSE.md). The SDK modules are Apache-2.0; code ported from restic is
BSD-2-Clause, see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
