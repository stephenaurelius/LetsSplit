# Let's Split

<p align="center"><img src="docs/preview.jpg" alt="
LetsSplit
 preview" width="100%"></p>

<sub>Concept preview illustration of the app.</sub>

A minimalist Android app for splitting a bill: pick the currency, scan the receipt, tag who had what, and share each person's total. Tax and service charges are detected automatically and split fairly.

## Download

Download **[LetsSplit.apk](https://github.com/stephenaurelius/LetsSplit/releases/latest/download/LetsSplit.apk)** (also on the [Releases page](https://github.com/stephenaurelius/LetsSplit/releases)), open it on your Android phone (8.0+), and allow "Install unknown apps" if asked.

## Features

- **Receipt scanning** with on-device OCR (Google ML Kit). No account, no API key, works offline.
- **Currency selection** before scanning, so numbers are read correctly (see below).
- **Main bill only**: store name, address, zip code, phone, date, table and order numbers are ignored; only the itemized section becomes items.
- **Automatic tax, service charge and discounts**: PPN, PB1, VAT, tax, service/servis/svc and discounts are detected and added to the bill.
- **Fair splitting**: each item can be shared by one or more people; tax, service and discounts are split in proportion to what each person ordered.
- **Quantity**: lines like `Hakau 93.000` + `3x @31.000` (or `2 x 15.000`) are read as quantity and price. Each item has a Quantity field and a "price each"; the total is price x quantity. If no quantity is found it defaults to 1. When one item has a quantity above 1, use the + / - buttons under it to set how many units each person had (e.g. A 1, B 2); the price is split by units.
- **Saved people**: names (with an optional phone number) are remembered automatically. In the "Who's splitting?" dialog tap the contacts button next to a person to pick a saved person or one from your phone contacts. Manage them under Profile.
- **Profile and bank accounts**: tap the profile icon on the home screen to add one or more bank accounts (bank name, account number, account name). They are added under the shared summary as "Transfer to:". Use the Include switch to leave an account out.
- **Manual entry** and editing of any item, charge or name.
- **Share** a WhatsApp-friendly summary, and **History** of saved bills.

## How to use

1. **Home > Start**.
2. **Choose the currency** of the bill (first time only; it is remembered). You can change it later from the "Currency" row in the same sheet. Scanning is only available once a currency is set.
3. **Take a photo**, **choose from gallery**, or **enter manually**. Keep the receipt flat, well lit, and fill the frame.
4. **Who's splitting?**: set the number of people and rename them if you like.
5. **Who had what?**: tap one or more people on each item (shared items are split equally). Tap an item to fix its name or price. Review the detected **Tax, service & discounts** section; edit, delete, or add a charge if needed. The screen tells you whether your total matches the receipt total.
6. **Summary**: each person's total with an expandable breakdown. **Share** sends the text; **Save** stores it in History.

## Supported currencies

IDR (default), USD, EUR, GBP, SGD, MYR, AUD, THB, PHP, INR, JPY, KRW, VND.

The currency controls how numbers are read, e.g. `25.000` is 25,000 rupiah in IDR, `12.50` is twelve dollars fifty in USD, and `12,50` / `1.250,00` are euro formats. For currencies with cents, bare integers such as table or order numbers are not mistaken for prices. Totals and shared text use the same currency.

Note: text recognition uses the Latin recognizer, so non-Latin words (Thai, Japanese, Korean, Vietnamese letters) are not read, but their numbers are.

## How receipt parsing works

1. OCR text is grouped into rows by position, so a name and its price in separate columns are joined.
2. The items region starts at the first run of item-and-price rows and ends at the subtotal or total. Header rows (addresses, zip codes, phone numbers, dates, `WS#`/`CHK`/table ids) are rejected.
3. Tax, service and discount rows (also forms like `Service 5% 12.500`, `PB1 (10%)`, and amounts on the next row) are collected, including ones printed after the total. "Tax included" informational lines are not double counted, and an unlabeled amount between subtotal and payment (e.g. a service charge printed under the outlet name) is treated as a charge.
4. Payment rows (cash, card, bank names, change) are ignored.

## Build from source

1. Open the folder in **Android Studio** (Ladybug 2024.2+) and let Gradle sync, then **Run**.
2. Or from a terminal with JDK 17-21: `gradle :app:assembleDebug` (APK in `app/build/outputs/apk/debug`).
3. Tests: `gradle :app:testDebugUnitTest` (parser unit tests in `app/src/test`).

## Project structure

```
app/src/main/java/com/letssplit/app/
|- MainActivity.kt
|- model/Models.kt             Bill, Person, BillItem, Charge
|- model/AppCurrency.kt        supported currencies and number formats
|- ocr/ReceiptScanner.kt       ML Kit wrapper
|- ocr/ReceiptParser.kt        OCR text -> items / tax / service / discount / total
|- logic/SplitCalculator.kt    per-person totals (proportional tax & service)
|- logic/ShareFormatter.kt     share text
|- logic/Money.kt              currency formatting & parsing
|- data/HistoryRepository.kt   history saved as JSON in app storage
`- ui/                         Compose screens, theme, components
```

## Customize

- **Add a currency**: add an entry to `model/AppCurrency.kt`.
- **Accent color**: `Brand` in `ui/theme/Theme.kt`.
- **Receipt keywords** (tax/service/total words): lists at the top of `ocr/ReceiptParser.kt`.
