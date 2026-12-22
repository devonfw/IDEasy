# IDEasy GUI design rules

These are the agreed design rules for the IDEasy GUI: colors, typography, icon sizes and components.
The colors are derived from the IDEasy logo: logo blue and logo grey on a dark sidebar, with a light workspace.
Every color, font, size and component style in the GUI must come from this file.
If you need something that is not listed here, extend this file first instead of inventing a value in a stylesheet.

## Colors

### Rules

1. **Logo Blue is a fill, never text on light areas.**
   On white or light backgrounds it has only 2.1:1 contrast.
   For blue text, links, lines, selection indicators and focus rings on light areas use **Deep Blue**.
2. **Buttons filled with Logo Blue get Button Ink text and icons, never white.**
   White on Logo Blue is 2.1:1 and fails the 4.5:1 minimum; Button Ink on Logo Blue is 7.0:1.
   This includes the icons, label and arrow of the split button.
3. **Logo Grey only appears on the dark sidebar.**
   On light backgrounds it is unreadable (1.6:1); use **Muted Text** there.
   Grey surfaces in the workspace use **Chrome** or **Control Border**, never Logo Grey.
4. **Status colors are only for status** (success, warning, error, info).
   Always pair them with an icon or wording, never rely on color alone.
   Use the matching tint as the background of a message, popup or highlighted log line.
5. **No colors outside this palette.** No named colors (`red`, `grey`, `blue`, `black`), no ad-hoc hex values
   and no semi-transparent black overlays to darken a color. Hover and pressed states use the named colors below.
6. **Text contrast must stay at or above 4.5:1.** Disabled content is the only exception.

### Brand and accent

| Name             | Hex       | Use for                                                                                                                                       | Do not use for                                        |
|------------------|-----------|-----------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------|
| Logo Blue        | `#49BEEB` | Primary and split buttons (with Button Ink text), hover and focus borders in the sidebar, logo wordmark                                       | Text or icons on light areas, white text on top of it |
| Blue Hover       | `#3AAEDB` | Primary and split button, hovered                                                                                                             |                                                       |
| Blue Pressed     | `#2C9FCC` | Primary and split button, pressed                                                                                                             |                                                       |
| Button Ink       | `#0A2A3A` | Text and icons on Logo Blue, Blue Hover and Blue Pressed                                                                                      |                                                       |
| Deep Blue        | `#0B6E99` | Links and text buttons, selected tab indicator, progress bars, checked checkboxes, keyboard focus ring on light areas, clickable status label |                                                       |
| Blue Tint        | `#E6F6FD` | Hovered or selected rows and list items, info message background                                                                              | Text                                                  |
| Blue Tint Border | `#9FDCF5` | Border of selected rows and info messages                                                                                                     | Text                                                  |
| Logo Grey        | `#CCCBCB` | Labels and secondary text in the sidebar, the `>_` in the logo                                                                                | Anything on light areas                               |

### Sidebar (dark)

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

### Workspace (light)

Everything to the right of the sidebar: welcome screen, tabs, IDE launcher, tool configuration, console, dialogs.

| Name           | Hex       | Use for                                                                                                       |
|----------------|-----------|---------------------------------------------------------------------------------------------------------------|
| Canvas         | `#F3F6F8` | Main area background, welcome screen, tab content, selected tab, every second row of a striped list           |
| Surface        | `#FFFFFF` | Cards (e.g. IDE launcher rows), lists and tables, inputs, dialogs and popups, console output area, secondary and icon buttons at rest |
| Chrome         | `#E9EEF1` | Tab bar, unselected tabs, status bar, table headers, hovered secondary buttons                                |
| Border         | `#D8E0E6` | Dividers, card, list and panel borders, tab outlines                                                          |
| Control Border | `#C9D4DB` | Borders of inputs, dropdowns, checkboxes, secondary and icon buttons. Background of pressed secondary buttons and toggled icon buttons |
| Text           | `#1B2730` | Primary text and icons                                                                                        |
| Muted Text     | `#5A6A75` | Secondary text, placeholders, column headers, status bar text, unselected tab labels, names of inactive tools |
| Disabled       | `#E6ECF0` | Background of disabled buttons and dropdowns                                                                  |
| Disabled Text  | `#9AA8B2` | Text of disabled buttons and dropdowns                                                                        |

### Status

| Name    | Color               | Tint (background)   | Use for                                                              |
|---------|---------------------|---------------------|----------------------------------------------------------------------|
| Success | `#2E7D4F`           | `#E8F5EC`           | "Ready" dot in the status bar, finished tasks, success messages      |
| Warning | `#A15C00`           | `#FFF4E0`           | Warnings, outdated tool versions, warning log lines                  |
| Error   | `#C62828`           | `#FDECEC`           | Errors, invalid inputs (2px border plus error icon), error log lines |
| Info    | Deep Blue `#0B6E99` | Blue Tint `#E6F6FD` | Info messages and hints                                              |

## Typography

| Style    | Font       | Weight  | Size | Use for                                     |
|----------|------------|---------|------|---------------------------------------------|
| Title    | Space Mono | Bold    | 32px | Title of a screen or view                   |
| Subtitle | Space Mono | Bold    | 20px | Section headings within a screen            |
| Body     | Inter      | Regular | 16px | All other text, including button labels     |

- Use only these three styles. No other fonts (e.g. Arial or system defaults) and no other sizes.
- Both fonts are open source (SIL Open Font License). Bundle them with the GUI and load them from its resources
  instead of relying on fonts installed on the user's machine.
- Text colors come from the palette: Text for primary text, Muted Text for secondary text.
- Console output is not covered by these styles yet.

## Icons

Icons come in three sizes. Scale an icon to fit its size and keep its aspect ratio; never stretch or crop it.

| Size   | Dimensions |
|--------|------------|
| Large  | 80 × 80 px |
| Medium | 48 × 48 px |
| Small  | 24 × 24 px |

## Buttons

Buttons are Material-inspired: 40px high, 8px corners, label in the Body style.
Every button has a default, hovered and pressed state, each with its own named color from the palette.
Do not darken buttons with black overlays, and do not use ripples or shadows.
Disabled buttons use Disabled as background and Disabled Text for the label.

| Button       | Use for                                                                                               | Default                                                        | Hovered                               | Pressed                                       |
|--------------|-------------------------------------------------------------------------------------------------------|----------------------------------------------------------------|---------------------------------------|-----------------------------------------------|
| Primary      | The primary action of a view or row, e.g. "Save", "Run", "Apply". One per view or row                 | Logo Blue, Button Ink label, no border                         | Blue Hover                            | Blue Pressed                                  |
| Secondary    | Secondary actions, e.g. "Cancel"                                                                      | Surface, Text label, 1px Control Border                        | Chrome, border stays Control Border   | Control Border as background                  |
| Split button | A primary action that has variations, e.g. "Update this project" and "Update all projects"            | Like primary, see below                                        | Blue Hover                            | Blue Pressed                                  |
| Icon button  | Small toggles that only show an icon, e.g. `>_`                                                       | Surface, 1px Control Border, Small icon (24px) in Text         | Chrome, border stays Control Border   | Toggled on: Control Border as background      |

### Split button

Always use the split button when a primary action has variations; never place two primary buttons next to each other for them.

- Left part: a play icon followed by the label of the main action. Clicking it runs the main action.
- Right part: a dropdown arrow (▾), separated from the left part by a 1px gap. Clicking it opens the variations.
- Both parts use the primary button colors. The icon, label and arrow are Button Ink, never white.
- The outer corners are rounded (8px); the corners at the gap are square.

## Common components

| Component                  | Background                    | Text / icon                                        | Border                                        | Notes                                                                                                                                                           |
|----------------------------|-------------------------------|----------------------------------------------------|-----------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Primary button             | Logo Blue                     | Button Ink                                         | none                                          | Hover: Blue Hover, pressed: Blue Pressed, disabled: Disabled + Disabled Text. One primary action per view or row ("IDE-Launcher öffnen", "Öffnen", "Speichern") |
| Secondary button           | Surface                       | Text                                               | Control Border                                | Hover: Chrome background. Pressed: Control Border background                                                                                                    |
| Split button               | Logo Blue                     | Button Ink                                         | none                                          | See [Split button](#split-button). Hover and pressed as primary button                                                                                         |
| Icon button                | Surface                       | Text                                               | Control Border                                | Hover: Chrome background. Toggled on: Control Border background                                                                                                 |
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
