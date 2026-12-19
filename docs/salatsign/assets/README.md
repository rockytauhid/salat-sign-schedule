# SalatSign brand assets

A pointed mosque dome around a mihrab niche holding three schedule bars, resting on two horizon lines.

## The mark

SalatSign is the notice board a mosque hangs on its wall. The mark draws that board as a building: a pointed dome for the mosque, a mihrab niche inside it for the direction of prayer, and three short bars in the niche for the day's prayer times. Two horizon lines beneath it ground the mark and echo the turning of the day at Maghrib. The master is monochrome and spare so it stays calm and dignified on a TV launcher, and a heavier small-size drawing keeps the dome, niche and base readable at 16 px.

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
| `salatsign-mark.svg` | Canonical mark using `currentColor`. |
| `salatsign-mark-black.svg` / `-white.svg` | Fixed ink and reverse variants. |
| `salatsign-mark-small.svg` | Dedicated small-size mark used for the 16 and 32 px favicons. |
| `salatsign-favicon.svg` | Rounded tile favicon. |
| `favicon.ico` | Multi-resolution 16/32/48 px favicon. |
| `favicon-16.png` / `-32.png` / `-48.png` | Exact raster favicon sizes. |
| `apple-touch-icon.png` | Opaque full-bleed 180 px touch icon. |
| `salatsign-app-icon-1024.png` | Opaque full-bleed app-icon master. |
| `salatsign-app-icon-preview-1024.png` | Transparent rounded-square preview. |
| `salatsign-avatar-512.png` | Social avatar with circle-safe placement. |
| `icon-composer-layers/` | Flat background and mark layers. |
| `salatsign-app-icon-preview.png` | App-icon comparison sheet. |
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
