# Delicacia Sphere apps

Native customer apps: `DelicaciaSphere/Customer/` (SwiftUI) and `android/` (Kotlin, Jetpack Compose). See `README.md`.

## Where the requirements come from

The backend and website are in the private repo `ibnay-Hussain/food-app`.

- **The decision records in `docs/adr/` from `0030-mobile-app-api.md` onward, 0030 included, are the app's requirements.** Earlier ones explain the backend.
- Work from the **`develop`** branch, never `main`, which is only the first setup.
- Before starting app work, pull the latest `develop`, look for new or changed records from 0030 onward, and build the apps to match them.
- The repo is large because of its pictures. To read only the documents and interface code:

  ```bash
  git clone --depth 1 --branch develop --filter=blob:none --sparse https://github.com/ibnay-Hussain/food-app.git
  git -C food-app sparse-checkout set docs resources/js resources/css
  ```

- Swagger is the contract: <https://staging-food.backcaps.com/docs?api-docs.json>

Last read: `develop` at `59b8de8` (30 December 2026). Newest record: 0030. Record 0031 (account pages, chat list, alerts without Firebase) is written on the branch `feature/api-customer-account`, not merged yet.

## Design

- Layouts follow the Figma file. Components and quality follow the Loaders app: Poppins and Plus Jakarta Sans, white cards with a hairline border and soft shadow, one header on every page, springy presses.
- Colors are the website's tokens (`resources/css/theme.css`), in all six schemes that `GET /app-config` can name. Never write a color directly in a screen; use `Theme` (iOS) or `Tokens.kt` (Android).
- Drinks, ingredients and toppings are drawn as vectors in `art/`. Run `python3 art/build.py` after a change; it writes the pictures for both apps. Never show a letter or an empty grey box in place of a picture.

## Rules

- Never work out money in the app. Show what the API answers.
- Never place an order on staging without asking first.
- Both apps change together: the same screens, words and pictures.
