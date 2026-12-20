# SalatSchedule brand assets

Four dots growing in size along a sun-path arc up to a crescent, above two horizon bars.

## The mark

SalatSchedule is the family's calm prayer-time companion on the living-room TV. The mark draws the day as an arc over a horizon: five marks for the five daily prayers, the first four dots growing as the day builds, and a crescent closing the arc where the day ends in the night prayer. The crescent faces back toward the dots, so the arc reads as one gesture rather than five separate marks. Beneath it sit the same two horizon bars as SalatSign, so the two apps are recognisably one family, while the rising arc, which replaces SalatSign's dome and niche, gives the home app its own warmer silhouette. A heavier small-size drawing keeps the dots, crescent and bars readable at 16 px.

The canonical mark remains monochrome. Color and the flat tile treatment
belong to derived assets, never to the core SVG.

## Palette

| Token | Hex |
| --- | --- |
| Ink | `#064E3B` |
| Paper | `#FBBF24` |
| Paper bright | `#FDE68A` |
| Paper shadow | `#F7BA24` |
| Background top | `#047857` |
| Background bottom | `#064E3B` |
| Accent | `#10B981` |

## Files

| File | What it is |
| --- | --- |
| `salatschedule-mark.svg` | Canonical mark using `currentColor`. |
| `salatschedule-mark-black.svg` / `-white.svg` | Fixed ink and reverse variants. |
| `salatschedule-mark-small.svg` | Dedicated small-size mark used for the 16 and 32 px favicons. |
| `salatschedule-favicon.svg` | Rounded tile favicon. |
| `favicon.ico` | Multi-resolution 16/32/48 px favicon. |
| `favicon-16.png` / `-32.png` / `-48.png` | Exact raster favicon sizes. |
| `apple-touch-icon.png` | Opaque full-bleed 180 px touch icon. |
| `salatschedule-app-icon-1024.png` | Opaque full-bleed app-icon master. |
| `salatschedule-app-icon-preview-1024.png` | Transparent rounded-square preview. |
| `salatschedule-avatar-512.png` | Social avatar with circle-safe placement. |
| `icon-composer-layers/` | Flat background and mark layers. |
| `salatschedule-app-icon-preview.png` | App-icon comparison sheet. |
| `favicon-preview.png` | Native-size favicon inspection sheet. |
| `design.json` | Palette, placement, story, and export settings. |
| `render.py` | Rebuilds all derived assets. |

## Regenerating

```sh
python3 -m pip install -r requirements.txt
python3 render.py --source . --output .
```

The full-bleed app icon, touch icon, and avatar are opaque. The rounded preview and flat mark
layer retain transparency.
