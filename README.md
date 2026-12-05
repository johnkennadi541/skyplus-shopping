# SkyPlus Shopping

Shared shopping list for a household — husband and wife work on the same list, in the
supermarket, one tap per item. Offline first: everything is written to the phone's
database and stays usable without internet.

- applicationId: `com.skyplus.shopping` (permanent — do not change)
- versionCode 9 · versionName 1.7.1
- minSdk 24 · targetSdk 35 · Kotlin 2.0 + Jetpack Compose (Material 3) + Room + DataStore

## What version 1.1 has

- Household list: a member name and a 6-character household code; both phones use the same code
- Checklist mode: filters All / To Buy / In Cart, one-tap check, clear checked
- Item detail: name, quantity, unit (pcs, kg, g, l, ml, pack, dozen), category, note, price estimate
- Who did what: every row shows who added it and who checked it
- Quick add: one-tap chips built from names already used
- Search, sort by added order / name / category
- Budget: spent, remaining, planned, progress bar and an over-budget warning
- Spend summary per category
- Voice quick entry (Android speech recogniser, Tamil `ta-IN`) and share the list as text
- SKYPLUS design system: indigo `#1E3A8A`, teal `#0D9488`, yellow `#FACC15` accent only, Poppins type scale

## What version 1.2 adds

- Couple chat inside the app, scoped to the household code: text, quick status chips
  (heading to store / at checkout / out of stock), attach a shopping item to a message,
  and convert any message into a list item with one tap. Long-press a message for those actions.
- Quick Staples: save an item's name, quantity, unit and category once, then re-add it with
  one tap from the chips on the list screen.
- Priority tag per item (Anytime / Today / This Week) with a badge on the row.
- Shopping time estimate card: about 2 minutes per pending item plus 3 minutes per aisle.
- Undo snackbar for check, delete and clear-checked.
- Sync status card: cloud on/off and how many local changes are waiting to be pushed.

## What version 1.3 refines

- The checklist filter and the sort order are remembered across app restarts.
- Typing a name that was bought before offers its last quantity, unit and price as one chip.
- Undo snackbars now name what changed ("Milk — checked", "3 items cleared").
- Chat has quick reply chips beside the status chips: Okay / Not needed / Buy another.
- The row badge is kept for Today only, so the list stays scannable inside a store; the
  time estimate and sync state are compact pills above the list instead of two cards.

## What version 1.7 adds

- Quantity stepper buttons are now 48 dp touch targets on their own row under the item name,
  so nothing is squeezed and long names get two lines with an ellipsis.
- Chip rows (staples, quick add, chat status and replies) wrap with vertical spacing.
- Chat attachment preview is a tonal chip; the attach picker shows each item with its
  quantity and unit, separated by dividers.

## What version 1.6 adds

- Inline quantity stepper (− / +) on every checklist row: 0.5 steps for kg and litres,
  1 step for pieces, never below the minimum.
- Duplicate guard: adding a name that is already in "To Buy" asks whether to bump the
  existing quantity or add a separate row, instead of quietly creating a duplicate.
- Share text is now grouped by aisle with quantities, prices, estimated total, spent and
  remaining budget.
- Import: paste a message, one item per line ("தக்காளி 2 kg", "1. Milk", "- பால் பொடி 500 g")
  and it becomes list rows in one tap. Parser lives in `data/ListParser.kt`.
- Finish Trip sheet: items bought, spent vs budget, over/under, and one-tap clear with Undo.

## What version 1.5 adds

AWS AppSync client and the offline sync queue.

- `data/sync/AppSyncClient.kt` — one HTTPS GraphQL POST over `HttpURLConnection` with the
  `x-api-key` header. No GraphQL library, no WebSocket, no new dependency.
- `data/sync/AppSyncOperations.kt` — the exact queries and mutations, plus the mapping
  between Room rows and the GraphQL input/output shapes (AppSync timestamps are seconds).
- `data/sync/SyncEngine.kt` — push then pull, per household:
  push every row with `isSynced = false`, mark it synced only after the server answers;
  then pull and merge. Conflict rule: newer `updatedAt` wins, and a locally unsynced row
  that is newer is never overwritten.
- Auto sync 1.5 s after a local write, plus a manual "Sync" pill on the list screen.
  When the endpoint is missing the app says so and does nothing else — it never calls out.

**Known limitation:** staple deletions stay local (schema version 3 has no `isDeleted` on
`staple_items`). Item and chat deletions do sync, because they are soft deletes.

## AppSync schema the app expects

```graphql
type ShoppingItem {
  id: ID!, householdId: ID!, name: String!, quantity: Float!, unit: String!,
  category: String!, note: String, priority: String!, estimatedPrice: Float!,
  isPurchased: Boolean!, addedBy: String, checkedBy: String,
  createdAt: AWSTimestamp!, updatedAt: AWSTimestamp!, isDeleted: Boolean!
}
type ChatMessage {
  id: ID!, householdId: ID!, senderName: String!, text: String!,
  linkedItemId: String, linkedItemName: String, isStatus: Boolean!,
  createdAt: AWSTimestamp!, isDeleted: Boolean!
}
type StapleItem {
  id: ID!, householdId: ID!, name: String!, quantity: Float!,
  unit: String!, category: String!, createdAt: AWSTimestamp!
}
input ShoppingItemInput { id: ID!, householdId: ID!, name: String!, quantity: Float!,
  unit: String!, category: String!, note: String, priority: String!,
  estimatedPrice: Float!, isPurchased: Boolean!, addedBy: String, checkedBy: String,
  createdAt: AWSTimestamp!, updatedAt: AWSTimestamp!, isDeleted: Boolean! }
input ChatMessageInput { id: ID!, householdId: ID!, senderName: String!, text: String!,
  linkedItemId: String, linkedItemName: String, isStatus: Boolean!,
  createdAt: AWSTimestamp!, isDeleted: Boolean! }
input StapleItemInput { id: ID!, householdId: ID!, name: String!, quantity: Float!,
  unit: String!, category: String!, createdAt: AWSTimestamp! }

type Query {
  listShoppingItems(householdId: ID!): [ShoppingItem]
  listChatMessages(householdId: ID!): [ChatMessage]
  listStapleItems(householdId: ID!): [StapleItem]
}
type Mutation {
  putShoppingItem(input: ShoppingItemInput!): ShoppingItem
  putChatMessage(input: ChatMessageInput!): ChatMessage
  putStapleItem(input: StapleItemInput!): StapleItem
}
```

DynamoDB tables in `ap-south-1`, partition key `householdId` (String), sort key `id` (String):
`items`, `chat`, `staples`. Resolvers are plain DynamoDB `PutItem` for the three mutations and
`Query` for the three list fields. Auth mode: API key.

Configuration values — never committed:

```
skyplus.sync.endpoint=https://xxxx.appsync-api.ap-south-1.amazonaws.com/graphql
skyplus.sync.apiKey=da2-xxxxxxxxxxxxxxxxxxxx
skyplus.sync.region=ap-south-1
```

Put them in `gradle.properties` locally, or as GitHub Actions secrets with the same names.

## What version 1.4 adds

Motion, kept short (150–220 ms) and skippable: list rows animate when they are filtered,
sorted or checked; the budget bar animates its progress; the compact pills resize smoothly
as their text changes; a checked row fades back; chat messages animate in and a conversion
to a list item shows a short confirmation. All durations collapse to zero when the system
"remove animations" setting is on (`ui/Motion.kt`).

## Not in this version

- Real-time sync between the two phones, for both the list and the chat. `data/SyncConfig.kt`
  is the single configuration point: put `skyplus.sync.endpoint` and `skyplus.sync.apiKey`
  in `gradle.properties` (or CI secrets) and they arrive as BuildConfig fields — nothing is
  committed. The GraphQL operations the backend must expose are listed in
  `SyncConfig.requiredOperations`. Until an endpoint exists the app is offline-only and says so.
- Nearby supermarkets, maps, travel time and shopping-time estimate — Phase 2, needs a
  Google Maps API key.
- Google Sign-In, Play Store release (signed AAB).

## Build

CI provisions Gradle 8.9 itself, so no wrapper jar is committed:

```
gradle :app:assembleDebug
```

`.github/workflows/build-apk.yml` builds the debug APK on every push to `main` and
uploads it as the artifact `skyplus-shopping-debug-apk`.

## Database

Room schema version 3 (`shopping_items`, `chat_messages`, `staple_items`). No Play Store
release has shipped yet, so the app still uses `fallbackToDestructiveMigration()`: a schema
change wipes local data. The first Play Store release must replace it with written
migrations and a migration test.

## Signing — stable key

The app is signed with one permanent keystore, so every new APK installs over the previous
one. The keystore is never in the repository; CI writes it from a secret into
`$RUNNER_TEMP` and passes four values through the environment:

| Secret | Meaning |
|---|---|
| `SKYPLUS_KEYSTORE_BASE64` | the `.p12` keystore, base64 encoded |
| `SKYPLUS_KEYSTORE_PASSWORD` | keystore password |
| `SKYPLUS_KEY_ALIAS` | key alias inside the keystore (`skyplus`) |
| `SKYPLUS_KEY_PASSWORD` | key password |

`app/build.gradle.kts` reads `SKYPLUS_KEYSTORE_PATH`, `SKYPLUS_KEYSTORE_PASSWORD`,
`SKYPLUS_KEY_ALIAS` and `SKYPLUS_KEY_PASSWORD`. When they are missing the build falls back
to the normal debug key, so the pipeline never breaks — it just produces a non-updatable APK.

Rules:

- Debug and release both use this identity, so a release build replaces a debug install
  without an uninstall.
- Back up the keystore and both passwords outside GitHub. Losing them means no future
  update can install over the existing app; the only recovery is a new applicationId.
- Changing the key once means one uninstall for every existing install.
- The certificate SHA-256 is public and printed by CI (`apksigner verify --print-certs`).
  The current upload certificate fingerprint is
  `4A:38:AE:D0:D3:F9:28:C4:6B:6E:5B:71:99:E3:4B:E9:E9:8A:22:9D:5E:B3:0D:79:FD:46:14:30:3D:BC:E9:F3`.

## Release rules

- `versionCode` increases by 1 for every Play Store upload.
- The release keystore is never committed; `.gitignore` blocks `*.jks` / `*.keystore`.
