# IDEasy GUI color palette

This is the agreed color palette for the IDEasy GUI.
It is derived from the IDEasy logo: logo blue and logo grey on a dark sidebar, with a light workspace.
Every color in the GUI must come from this file.
If you need a color that is not listed here, extend this file first instead of inventing a value in a stylesheet.

## Rules

1. **Logo Blue is a fill, never text on light areas.**
   On white or light backgrounds it has only 2.1:1 contrast.
   For blue text, links, lines, selection indicators and focus rings on light areas use **Deep Blue**.
2. **Buttons filled with Logo Blue get Button Ink text and icons, never white.**
   White on Logo Blue is 2.1:1 and fails the 4.5:1 minimum; Button Ink on Logo Blue is 7.0:1.
3. **Logo Grey only appears on the dark sidebar.**
   On light backgrounds it is unreadable (1.6:1); use **Muted Text** there.
4. **Status colors are only for status** (success, warning, error, info).
   Always pair them with an icon or wording, never rely on color alone.
   Use the matching tint as the background of a message, popup or highlighted log line.
5. **No colors outside this palette.** No named colors (`red`, `grey`, `blue`) and no ad-hoc hex values.
6. **Text contrast must stay at or above 4.5:1.** Disabled content is the only exception.

## Brand and accent

| Name             | Hex       | Use for                                                                                                                                       | Do not use for                                        |
|------------------|-----------|-----------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------|
| Logo Blue        | `#49BEEB` | Primary buttons (with Button Ink text), hover and focus borders in the sidebar, logo wordmark                                                 | Text or icons on light areas, white text on top of it |
| Blue Hover       | `#3AAEDB` | Primary button, hovered                                                                                                                       |                                                       |
| Blue Pressed     | `#2C9FCC` | Primary button, pressed                                                                                                                       |                                                       |
| Button Ink       | `#0A2A3A` | Text and icons on Logo Blue, Blue Hover and Blue Pressed                                                                                      |                                                       |
| Deep Blue        | `#0B6E99` | Links and text buttons, selected tab indicator, progress bars, checked checkboxes, keyboard focus ring on light areas, clickable status label |                                                       |
| Blue Tint        | `#E6F6FD` | Hovered or selected rows and list items, info message background                                                                              | Text                                                  |
| Blue Tint Border | `#9FDCF5` | Border of selected rows and info messages                                                                                                     | Text                                                  |
| Logo Grey        | `#CCCBCB` | Labels and secondary text in the sidebar, the `>_` in the logo                                                                                | Anything on light areas                               |

## Sidebar (dark)

The navigation sidebar on the left. Fields sit directly on the sidebar background; there are no grey boxes around them.

| Name                  | Hex       | Use for                                                                                 |
|-----------------------|-----------|-----------------------------------------------------------------------------------------|
| Sidebar               | `#15222C` | Background of the navigation sidebar                                                    |
| Field                 | `#1F303C` | Background of dropdowns and inputs in the sidebar                                       |
| Field Border          | `#34495A` | Outline of sidebar fields at rest. On hover and focus the outline switches to Logo Blue |
| Field Text            | `#EAF1F5` | Values in sidebar fields, any primary text on the sidebar                               |
| Field Placeholder     | `#A9B8C2` | Placeholder text in sidebar fields ("Projekt wählen")                                   |
| Field Disabled        | `#19272F` | Background of a disabled sidebar field                                                  |
| Field Disabled Border | `#2A3C48` | Outline of a disabled sidebar field                                                     |
| Field Disabled Text   | `#6F8290` | Text of a disabled sidebar field                                                        |

## Workspace (light)

Everything to the right of the sidebar: welcome screen, tabs, IDE launcher, tool configuration, console, dialogs.

| Name           | Hex       | Use for                                                                                                       |
|----------------|-----------|---------------------------------------------------------------------------------------------------------------|
| Canvas         | `#F3F6F8` | Main area background, welcome screen, tab content, selected tab, every second row of a striped list           |
| Surface        | `#FFFFFF` | Cards (e.g. IDE launcher rows), lists and tables, inputs, dialogs and popups, console output area             |
| Chrome         | `#E9EEF1` | Tab bar, unselected tabs, status bar, table headers                                                           |
| Border         | `#D8E0E6` | Dividers, card, list and panel borders, tab outlines                                                          |
| Control Border | `#C9D4DB` | Borders of inputs, dropdowns, checkboxes and secondary buttons                                                |
| Text           | `#1B2730` | Primary text and icons                                                                                        |
| Muted Text     | `#5A6A75` | Secondary text, placeholders, column headers, status bar text, unselected tab labels, names of inactive tools |
| Disabled       | `#E6ECF0` | Background of disabled buttons and dropdowns                                                                  |
| Disabled Text  | `#9AA8B2` | Text of disabled buttons and dropdowns                                                                        |

## Status

| Name    | Color               | Tint (background)   | Use for                                                              |
|---------|---------------------|---------------------|----------------------------------------------------------------------|
| Success | `#2E7D4F`           | `#E8F5EC`           | "Ready" dot in the status bar, finished tasks, success messages      |
| Warning | `#A15C00`           | `#FFF4E0`           | Warnings, outdated tool versions, warning log lines                  |
| Error   | `#C62828`           | `#FDECEC`           | Errors, invalid inputs (2px border plus error icon), error log lines |
| Info    | Deep Blue `#0B6E99` | Blue Tint `#E6F6FD` | Info messages and hints                                              |

## Common components

| Component                  | Background                    | Text / icon                                        | Border                                        | Notes                                                                                                                                                           |
|----------------------------|-------------------------------|----------------------------------------------------|-----------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Primary button             | Logo Blue                     | Button Ink                                         | none                                          | Hover: Blue Hover, pressed: Blue Pressed, disabled: Disabled + Disabled Text. One primary action per view or row ("IDE-Launcher öffnen", "Öffnen", "Speichern") |
| Secondary button           | Surface                       | Text                                               | Control Border                                | Hover: Blue Tint background                                                                                                                                     |
| Link / text button         | none                          | Deep Blue                                          | none                                          | Underline on hover                                                                                                                                              |
| Sidebar dropdown           | Field                         | Field Text (placeholder: Field Placeholder)        | Field Border                                  | Hover and focus: Logo Blue border. Disabled: Field Disabled colors                                                                                              |
| Workspace dropdown / input | Surface                       | Text                                               | Control Border                                | Focus: Deep Blue ring. Invalid: 2px Error border plus error icon                                                                                                |
| Checkbox                   | Surface, checked: Deep Blue   | check mark: white                                  | Control Border                                |                                                                                                                                                                 |
| Tab bar                    | Chrome                        |                                                    | Border line at the bottom                     |                                                                                                                                                                 |
| Selected tab               | Canvas                        | Text                                               | Border, 2px Deep Blue indicator at the bottom |                                                                                                                                                                 |
| Unselected tab             | Chrome                        | Muted Text                                         | Border                                        |                                                                                                                                                                 |
| List / table               | Surface, striped rows: Canvas | Text                                               | Border                                        | Header: Chrome or Canvas background, bold Muted Text. Hover and selection: Blue Tint                                                                            |
| Card (IDE launcher row)    | Surface                       | Text                                               | Border                                        | Replaces the drop shadow                                                                                                                                        |
| Status bar                 | Chrome                        | Muted Text                                         | Border line at the top                        | Ready dot: Success. Clickable status: Deep Blue                                                                                                                 |
| Message / popup            | status tint                   | status color for icon and title, Text for the body | status color, 1px                             |                                                                                                                                                                 |
| Console                    | Surface                       | Text                                               | Border                                        | Error lines: Error on Error tint. Warning lines: Warning on Warning tint. Debug and trace lines: Muted Text                                                     |
