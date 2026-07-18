# Bank Shelf

Adds customizable quick-access sections to the bank.

Bank Shelf adds a movable companion panel to the Old School RuneScape bank. Pin frequently used items to exact slots, organize them into named sections, and interact with them using familiar bank controls.

## Features

- Create named, color-coded quick-access sections.
- Drag bank items onto exact shelf slots.
- Rearrange pinned items using configurable Swap or Insert behavior.
- Use normal clicks and bank-style quantity menus.
- Match potion doses, jewelry charges, and similar item variants.
- Configure the grid, spacing, padding, slot colors, and panel theme.
- Move the shelf anywhere within the bank interface's permitted area.
- Keep visual and interactive bounds clipped consistently with the game UI.

## Build

Bank Shelf targets Java 11 and includes the Gradle wrapper.

```text
./gradlew clean test shadowJar
```

On Windows, use `gradlew.bat`. The development client can be started with the `run` Gradle task.

## Status

Bank Shelf is currently distributed through GitHub and is not yet available from the RuneLite Plugin Hub.

## License

Bank Shelf is available under the [BSD 2-Clause License](LICENSE).
