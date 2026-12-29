# NEXORA MARKET

Android marketplace app built with Kotlin, Jetpack Compose and Firebase.

## Current app capabilities

### Customer experience
- Email/password registration and sign-in, password reset, and configured Google sign-in.
- Product catalogue with categories, search, sorting and availability filters.
- Product detail pages with product photos where a listing supplies a valid image URL.
- Cart and checkout with customer detail auto-fill, address validation, live-catalogue checks, stale-price checks, and stock re-checks before submission.
- Customer cancellation requests for Pending/Confirmed orders and return/refund requests for Delivered orders, routed to the support inbox. These are requests for staff review and do not automatically change order status or issue refunds.
- Cash on Delivery checkout for Pakistan only.
- Customer profile and address book.
- Order history and status tracking.
- Wishlist and recently viewed products.
- Support messaging and order status notifications.
- Rewards and voucher information with unavailable features clearly identified.

### Seller experience
- Seller application submission and application status.
- Product creation after seller approval.
- Product price and stock editing.
- Seller-specific order queue with only that seller’s order lines and subtotal.
- Seller fulfillment status workflow: Pending → Confirmed → Processing → Shipped → Out for Delivery → Delivered, with cancellation from eligible early stages.
- Product deletion confirmation.
- Input validation and loading/error feedback.

### Store administration
- Owner-only dashboard and seller application review.
- Product and order administration.
- Sequential order status changes enforced by Firestore security rules.
- Support inbox and order status push notifications through Cloud Functions.

## Build and validation

GitHub Actions runs:
- Cloud Functions JavaScript syntax validation (node --check functions/index.js).
- Android unit-test task (gradle testDebugUnitTest), including checkout validation cases.
- Debug APK build (gradle assembleDebug).
- Release Android App Bundle build (gradle bundleRelease).

The workflow uploads a debug APK and an unsigned release AAB as separate artifacts. The AAB must be signed with the app's protected production signing key before Play Store release.

## Firebase deployment

The repository contains:
- firestore.rules — Firestore access control.
- functions/index.js — order status notification function.
- firebase.json — Firebase deployment configuration.

Deploy only after reviewing the target Firebase project and rules:

```sh
firebase deploy --only firestore:rules,functions
```

Do not commit service-account credentials, private signing keys, API secrets, or production tokens.

## Production readiness — remaining integrations

This repository is not yet a complete Daraz-scale production marketplace. The current checkout is Cash on Delivery only and is restricted to Pakistan. Before public launch, the business must configure and test:
- A supported online payment gateway and server-side payment verification.
- Courier/shipping provider integration, serviceability, delivery charges, tracking and returns.
- Seller settlement/payout accounting and a customer-facing aggregation of multi-seller fulfillment statuses (seller status is currently maintained in each seller’s private order record; the owner retains the master customer order status).
- Refunds, cancellations and dispute handling.
- Production product catalogue, seller verification, inventory operations and customer support staffing.
- Privacy policy, terms, data retention, monitoring, backups and security review.
- Release signing, Play Console setup, device testing and end-to-end QA.

Demo catalogue entries are samples and must not be represented as purchasable stock. Real product listings require accurate seller-supplied details, current inventory and valid image URLs.

## Project structure

- app/ — Android application.
- functions/ — Firebase Cloud Functions.
- firestore.rules — Firestore security rules.
- .github/workflows/build.yml — CI build and validation workflow.
## Website preview

The repository root contains a responsive NEXORA MARKET website preview (`index.html`) with catalogue search and category filters. It is also configured as an installable progressive web app using `app.webmanifest` and an offline cache in `sw.js`.

A GitHub Actions workflow (`.github/workflows/deploy-website.yml`) prepares and deploys the website to GitHub Pages when the Pages feature is enabled for this repository. The workflow is not proof of a live deployment; check its run and the repository Pages settings for the published URL.

The website is currently a catalogue/brand preview only. It does not yet connect to Firebase authentication, live Firestore inventory, customer carts/orders, seller operations, payment gateways or courier APIs. Demo catalogue items remain unavailable and cannot be purchased from the website.
