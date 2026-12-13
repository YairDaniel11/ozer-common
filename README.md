# ozer-common

הקוד שמשותף ל"עוזר אישי" ולאפליקציות הנלוות (שעון, לוח, פנקס, מקליט), במקום אחד.

כל אפליקציה ממשיכה להחזיק עותק משלה (package-private, בחבילה שלה), כמו היום, כך שהבנייה לא משתנה.
המאגר הזה הוא מקור האמת, ובדיקת הסטייה ב-CI מוודאת שאף עותק לא השתנה לבד.

## מה יש כאן

- `src/` - הגרסה המשותפת, עם `package PKG;` במקום שם החבילה:
  - חישובים: `HebDate`, `Zmanim`, `SunTimes`, `Holidays`, `HebNum`, `DafYomi`, `Parasha` (נלקחו מהעוזר, ozer-ishi-android commit 42de055, וזהים לעותקים בכל האפליקציות).
  - גיבוי: `BackupFormat` (כותרת אחידה, שם הגיבוי הקודם, דחיית קובץ זר או גרסה חדשה), `SharedBackup` (עותק ב-Documents/Ozer באנדרואיד 10+, ושחזור דרך בוחר הקבצים).
  - root: `PrivateCopy` (במקום `chmod -R 777`).
- `templates/test/` - בדיקות JUnit לאותן מחלקות, ותבניות `UpdaterTest` ו-`LinkContractTest` (עם `APPNAME`, `SRCFILE`, `CALLS` שממלאים לכל אפליקציה).
- `tools/DriftCheck.java` - בדיקת הסטייה. Java 11 ומעלה, בלי תלויות.

לא כל אפליקציה צריכה את כל הקבצים: הבדיקה משווה רק קבצים שיש לאפליקציה.

## שימוש

```
java tools/DriftCheck.java . ../ozer-luach-android          # בדיקה
java tools/DriftCheck.java . ../ozer-luach-android --sync   # העתקת הגרסה המשותפת לאפליקציה
```

ההשוואה מתעלמת מהערות, משורת ה-package ומרווחים. קוד שונה (גם תו אחד) = סטייה, יציאה עם 1.

## תיקון בקוד משותף

1. מתקנים כאן, ב-`src/`.
2. מריצים `--sync` על כל מאגר שיש לו את הקובץ, ומריצים שם את הבדיקות.
3. מעלים את ozer-common ואת המאגרים יחד. עד שמאגר מסונכרן, בדיקת הסטייה שלו ב-CI נכשלת, וזו הכוונה.

## ב-CI של כל אפליקציה

שלב בעבודת `test`, אחרי התקנת ה-JDK:

```yaml
      - name: Shared code matches ozer-common
        run: |
          if git clone --depth 1 https://github.com/YairDaniel11/ozer-common.git "$RUNNER_TEMP/ozer-common"; then
            java "$RUNNER_TEMP/ozer-common/tools/DriftCheck.java" "$RUNNER_TEMP/ozer-common" .
          else
            echo "::warning::ozer-common is not on GitHub yet; drift check skipped"
          fi
```

עד שהמאגר ozer-common קיים בגיטהאב (ציבורי, כמו האפליקציות), השלב רק מזהיר ולא מפיל את הבנייה.

## מה העוזר (ozer-ishi-android) צריך

- אותו שלב ב-`.github/workflows` שלו. היום שבעת קבצי החישוב אצלו זהים לגרסה כאן, כך שהבדיקה עוברת בלי שינוי בקוד.
- כשמשנים שם אחד מהקבצים האלה - לשנות כאן ולסנכרן, ולא רק בעוזר.
- `Updater` בעוזר: כדאי להעביר גם אותו ל-Handler שנוצר בשימוש הראשון, כמו באפליקציות הנלוות, כדי שיהיה אפשר לבדוק אותו ב-JVM.
- `LinkContractTest` באפליקציות מחזיק את רשימת המתודות שהעוזר קורא להן. כשהעוזר מתחיל לקרוא למתודה חדשה, מוסיפים אותה לרשימה באפליקציה המתאימה.
