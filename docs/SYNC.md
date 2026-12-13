# How Atlas sync works

This is the wire format Atlas speaks over Wi-Fi, written down so other apps (Luminescent already does) can join in. The Kotlin side lives in `shared/src/shared/kotlin/com/forsakenblank/atlas/sync/`.

## Connecting

The PC hosts on TCP port **47830** and shows its address and a 6 digit code. The phone connects (a PC can also connect to another PC). Phones do not host. Each request is its own connection: connect, send one frame, read one frame, close.

A frame is:

```
"ATLS"  |  1 byte type  |  4 byte big endian length  |  body
```

- Type `0` is a sealed JSON message. The body is a 12 byte nonce, then AES-256-GCM ciphertext with the 16 byte tag at the end.
- Type `1` is a plain UTF-8 error message, like `Wrong code`.

The key is `PBKDF2-HMAC-SHA256(code, salt "atlas-sync-1", 120000 rounds, 32 bytes)`. A frame sealed with the wrong code can not be opened, so the host replies `Wrong code` and after ten of those stops hosting.

## Requests

Every request carries `action`, `deviceId`, `peerId` (the same id), `name` and `kind` (`Phone` or `PC`).

| action | sent by | reply |
|---|---|---|
| `hello` | the device connecting | `deviceId`, `name`, `kind`, `app`, `protocol`, and optionally `accepts` |
| `records` | the device connecting | `records`: everything the host has, `point`: the host's sync point with this device, `baseDigest`: see below |
| `apply` | the device connecting | `{"ok": true}` once the host has written everything |

`apply` carries `syncId` (asking twice with the same one changes nothing), `upserts`, `deletes`, `relinks` and `baseline`.

`accepts` is for a host that only keeps some things, for example `{"kinds": ["item", "log"], "items": ["NOTE", "TRACKER:TIMER"]}`. The connecting device leaves everything else out of the comparison, so it is never mistaken for deleted.

## Records

Every row is `{"kind", "uid", "fields"}`. Kinds are `account`, `item`, `subject`, `slot`, `term`, `log`, `event`, `task`, `countdown`, `entry`, `quick`, `daynote`, `theme`, and since 1.1 `game` (a score counter game), `noteversion` (a saved copy of a note), `attachment` (a picture in a note, base64), `budget`, `bill` and `goal` (a savings goal). Fields are the row's own columns with any id pointing at another row swapped for that row's uid (`parentId`, `trackerId`, `subjectId`, `folderId`, `accountId`, `itemId`). A task's `parentId` points at another task (a subtask). An item also carries `note`, `sheet`, `tracker` and `tags` when it has them.

Fields added in 1.1 are left out of the fingerprint while they are empty, so rows made before them keep their fingerprint: a task's `parentId`, `planStart`, `planMinutes` and `history` when null and `stage` when 0, and a tracker's `goalPeriod`, `reminders` and `groupName` when null. A device that does not know the new kinds can leave them out with `accepts`.

A record's **fingerprint** is the first 22 characters of the unpadded url-safe base64 of `SHA-256(kind + canonical(fields without "created" and "updated"))`. Canonical JSON sorts object keys at every level and writes no spaces. `SyncVectorsTest` pins a few values both sides must agree on.

## Merging

Sync works the way Prism's does. Each device keeps its own **sync point** for every other device: every record's key (`kind/uid`) and fingerprint as they were on that device right after the two last synced. The host sends its point with `records`; a host that sends none (Luminescent, older Atlas) is taken to remember what was sent to it last time as `baseline`, when its `baseDigest` matches.

The connecting device compares both sides with both points and lists every change, in two directions, to tick or untick:

- new on one side: it goes to the other, unticked it is offered again next time
- changed on one side only: it replaces the other side's copy, unticked it is skipped for good
- deleted on one side: it is deleted on the other, ticked unless the other side changed it since
- changed on both: it is listed both ways, the newer edit ticked, and ticking one unticks the other
- made on both before they ever synced (the same tracker name, the inbox): the host's uid is **relinked** to this one and they become one row

After `apply` each device saves what it now holds as its new sync point, so anything left unticked stays as it is on each side.

Tracker logs and money entries are rows of their own, so time and money from both sides simply add up.
