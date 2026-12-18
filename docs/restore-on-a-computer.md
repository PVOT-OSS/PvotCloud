<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: AGPL-3.0-or-later
-->

# Restore a backup on a computer

You can open a Pvot Cloud backup on a computer without the app. You need the backup folder and
your 12-word recovery phrase. These steps are for Linux. restic and rustic also run on macOS and
Windows.

## What the backup folder is

Pvot Cloud writes a [restic](https://restic.net) repository: repository format version 2, zstd
compression, scrypt keys. The folder holds `config`, `keys/`, `index/`, `snapshots/` and `data/`.
Everything in it is encrypted. Each backup run adds one snapshot.

- A local backup is the folder you picked: on the phone, an SD card or a USB drive.
- A cloud backup is the `Pvot Cloud` folder in your account, for example
  `https://murena.io/remote.php/dav/files/<user-id>/Pvot%20Cloud/`.

The repository password is the recovery phrase: the 12 words in lowercase, joined by single
spaces.

Photos you sync to an account's Photos folder are normal files. Open them in the account's Files
or Gallery. They are not in the backup.

Note: the cloud steps below were written from the restic, rustic, rclone and Nextcloud docs. They
were not yet run against a real repository. Items marked "unverified" need a first real run to
confirm.

## Before you start

1. Install restic 0.14 or later. Older versions cannot read compressed repositories. Check with
   `restic version`. Distribution packages can be old; static binaries are at
   https://github.com/restic/restic/releases.
2. Write the phrase to a file that only you can read, with no newline at the end:

   ```sh
   mkdir -p ~/pvot-restore
   umask 077; printf '%s' 'word1 word2 ... word12' > ~/pvot-restore/phrase
   ```

   Start the line with a space so that it stays out of shell history (bash with
   `HISTCONTROL=ignorespace`, zsh with `setopt HIST_IGNORE_SPACE`). Do not pass the phrase with
   `-p` or `RESTIC_PASSWORD` on a shared computer: other users can read them from `/proc`.

## Restore from a local folder, SD card or USB drive

Copy the backup folder to the computer, or plug in the drive. Then:

```sh
restic -r /path/to/backup --password-file ~/pvot-restore/phrase snapshots
restic -r /path/to/backup --password-file ~/pvot-restore/phrase ls latest
restic -r /path/to/backup --password-file ~/pvot-restore/phrase restore latest --target ~/pvot-restore/out
```

Use a snapshot id instead of `latest` to restore an older backup. Add `:/some/path` after the
snapshot to restore only part of it. To check that the backup is whole, run
`restic -r /path/to/backup --password-file ~/pvot-restore/phrase check --read-data`.

## Restore from a Nextcloud or Murena account

restic cannot reach WebDAV by itself. Use rustic, or restic with rclone.

### Get an app password and your user id

1. Sign in at https://murena.io (or your Nextcloud server). Open **Settings** > **Security**.
2. Under **Devices & sessions**, type a name such as `pc-restore` and click
   **Create new app password**. Copy the login name and password. They are shown only once.
3. Open **Files** > **Files settings** (bottom left) > **WebDAV**. The URL ends in
   `/remote.php/dav/files/<user-id>/`. Your user id can differ from your email; copy it from here.

An app password has the same rights as your account. It cannot be made read-only. Revoke it when
you are done.

Quick test (curl asks for the app password):

```sh
curl -u '<user-id>' -X PROPFIND -H 'Depth: 1' \
  'https://murena.io/remote.php/dav/files/<user-id>/Pvot%20Cloud/' | head -c 600
```

You should see `config`, `keys/`, `index/`, `snapshots/` and `data/`.

### With rustic

1. Download the release for your computer from https://github.com/rustic-rs/rustic/releases
   (for example `rustic-<version>-x86_64-unknown-linux-musl.tar.gz`) and unpack it:

   ```sh
   cd ~/pvot-restore
   tar xzf rustic-*-x86_64-unknown-linux-musl.tar.gz && ./rustic --version
   ```

2. Create the profile `~/.config/rustic/pvot.toml` and run `chmod 600` on it:

   ```toml
   [repository]
   repository = "opendal:webdav"
   password-file = "/home/<you>/pvot-restore/phrase"

   [repository.options]
   endpoint = "https://murena.io"
   root = "/remote.php/dav/files/<user-id>/Pvot Cloud/"
   username = "<user-id>"
   password = "<app-password>"
   disable_depth_infinity = "true"
   ```

   Option values must be strings. Keep the trailing `/` on `root`. Paths are case-sensitive.
   Note (unverified): `root` should hold a literal space. If you get 404, try `Pvot%20Cloud`
   instead, but never both.

3. Run:

   ```sh
   ./rustic -P pvot repoinfo
   ./rustic -P pvot snapshots
   ./rustic -P pvot ls latest
   ./rustic -P pvot restore latest ~/pvot-restore/out
   ```

   `restore` takes `snapshot[:path]`, as restic does. `./rustic restore --help` lists
   `--dry-run` and the other flags.

### With restic and rclone

```sh
rclone config create murena webdav \
  url='https://murena.io/remote.php/dav/files/<user-id>/' \
  vendor=nextcloud user='<user-id>' pass="$(rclone obscure '<app-password>')"
rclone lsd 'murena:Pvot Cloud'

restic -r 'rclone:murena:Pvot Cloud' --password-file ~/pvot-restore/phrase snapshots
restic -r 'rclone:murena:Pvot Cloud' --password-file ~/pvot-restore/phrase restore latest --target ~/pvot-restore/out
```

Note (unverified): newer rclone versions obscure `pass` in `config create` by themselves. If the
login fails, pass the plain app password.

### If something goes wrong

- "wrong password or no key found": check the word order, single spaces, lowercase, and that the
  file has no Windows line ending.
- Slow or refused requests: Nextcloud slows down an address after failed logins. Fix the user id
  or password, wait, then try again. With rclone, add `--transfers 2 --tpslimit 5`.
- `check --read-data` and a full restore download the whole backup. Make sure the disk has room.

## Do not change the backup from the computer

Only the phone should write to the repository. Restore, `ls`, `snapshots` and `check` only read
it. Do not run `forget`, `prune`, `unlock` or `init` from the computer.

## Keep the phrase safe

The 12 words are the only way to open the backup. Nobody can reset them, not even your
cloud provider. Keep a copy on paper or in a password manager, away from the phone. Anyone with
the words and the backup folder can read your data.

## Clean up afterwards

```sh
shred -u ~/pvot-restore/phrase
rm ~/.config/rustic/pvot.toml
rclone config delete murena
rm -rf ~/.cache/rustic ~/.cache/restic
```

Then revoke the app password: **Settings** > **Security** > **Devices & sessions** >
`pc-restore` > **Revoke**.
