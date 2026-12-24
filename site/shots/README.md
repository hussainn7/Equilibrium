# Screenshots

The page shows drawings until real screenshots are here. To replace a drawing, put images in this folder with these names and push. The workflow in `.github/workflows/pages.yml` writes `list.json` and the page picks them up.

| File | Shows | Keep |
| --- | --- | --- |
| `today-light.png`, `today-dark.png` | Today, scrolled to the top | full width, the page crops the bottom at 390 : 876 |
| `sleep-light.png`, `sleep-dark.png` | Sleep | crops at 390 : 743, just above the tabs |
| `trends-light.png`, `trends-dark.png` | Trends, Balance, week | crops at 390 : 743, just above the tabs |
| `home-light.png`, `home-dark.png` | Home Screen with widgets | crop it yourself, about 338 : 353 |
| `lock-dark.png` | Lock Screen with widgets | crop it yourself, about 338 : 230 |

`.png`, `.webp` and `.jpg` work. One theme is enough: it is then used for both. About 800 px wide is plenty, and WebP keeps the page light. Use demo data, never your own.

To see them locally, write the list by hand, for example `["today-light.png"]`, and serve the `site` folder.
