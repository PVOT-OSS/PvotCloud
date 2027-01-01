<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Pvot Cloud

Encrypted backups of your phone to a folder, SD card or USB drive you choose, and one place to see
your cloud account's storage. Sign in to Murena Workspace, Nextcloud or ownCloud on the server's own
page; Pvot Cloud talks to no other server and has no account of its own.

Backups use the [restic](https://restic.net) format, so you can check and restore them on a computer
with your 12-word recovery phrase. Apps can add their own data and sign-ins with the
[Pvot Cloud SDK](https://pvot-oss.github.io/developer/cloud/).

To restore a backup on a computer, see [docs/restore-on-a-computer.md](docs/restore-on-a-computer.md).
What the app protects and what it does not is in [docs/threat-model.md](docs/threat-model.md).

Clone with `--recurse-submodules`; PvotLib is a submodule.

AGPL-3.0-or-later. The SDK modules are Apache-2.0; code ported from restic is BSD-2-Clause, see
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
