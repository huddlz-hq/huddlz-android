# Working on huddlz for Android

## Words

- One gathering is a "huddl", several are "huddlz", and the product is "huddlz",
  always lowercase. Never call them events or huddles.
- Write plainly and briefly, in the app and in docs.

## Commits

- Use Conventional Commits.
- No AI attribution: no co-author trailers and no generated-by lines.

## Code

- Keep it small. Prefer what Compose, Kotlin and the API already do over new
  layers.
- View models hold everything a screen shows. Screens only draw it and pass on
  taps.
- Every request goes through `Huddlz`, which adds the sign-in and ends it when
  the server says it is over.
- Show a huddl's times in its own time zone.
- Never send the session token to an address that came from a response.

## Tests

- Test what a person would notice: "a failed search can be tried again".
- Use the real view models and client, and fake only the server with
  `FakeServer`. Keep the fake as strict as the real one.
- Try changes on an emulator too. Fakes can't catch everything: the first RSVP
  failed on a real server while every test passed.

## Related repositories

- `huddlz-hq/huddlz`: the website and API. `docs/` explains access rules and
  notifications.
- `huddlz-hq/huddlz-ios`: the iOS app. Look there first for how a feature
  should behave.
