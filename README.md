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
2. אפשר להריץ `--sync` מקומית על מאגר שיש לו את הקובץ, ולהריץ שם את הבדיקות לפני ההעלאה.
3. מעלים את ozer-common. הסנכרון האוטומטי (למטה) פותח בקשת מיזוג בכל אפליקציה; עד שהיא ממוזגת, בדיקת הסטייה באפליקציה נכשלת, וזו הכוונה.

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

השלב משכפל את ozer-common בלי טוקן, ולכן המאגר צריך להיות ציבורי, כמו האפליקציות. כל עוד הוא לא קיים בגיטהאב, או פרטי, השלב רק מזהיר ולא מפיל את הבנייה.

## סנכרון אוטומטי

כל שינוי ב-`src/` או ב-`tools/` שנכנס ל-main כאן מפעיל את `.github/workflows/sync.yml`. התהליך מעתיק את הקוד המשותף לכל אחת מחמש האפליקציות (העוזר וארבע הנלוות), ופותח בה בקשת מיזוג (PR) בענף `ozer-common-sync`. אם כבר פתוחה בקשה כזו, הוא מעדכן אותה.
אין דחיפה ישירה ל-main: ה-CI של האפליקציה רץ על הבקשה, ואתה ממזג.
אפשר גם להפעיל ידנית: Actions > Sync shared code to apps > Run workflow.

הגדרה חד-פעמית (את הטוקן יוצרים בעצמך):

1. בגיטהאב: Settings > Developer settings > Personal access tokens > Fine-grained tokens > Generate new token.
2. Resource owner: החשבון שלך. Repository access: Only select repositories, ולבחור את חמש האפליקציות (ozer-ishi-android, ozer-clock-android, ozer-luach-android, ozer-notes-android, ozer-recorder-android).
3. Permissions > Repository permissions: Contents - Read and write, Pull requests - Read and write. שום הרשאה אחרת.
4. תוקף: עד שנה. כשהוא פג, הסנכרון נכשל עם שגיאת הרשאה, ויוצרים טוקן חדש באותה דרך.
5. במאגר ozer-common: Settings > Secrets and variables > Actions > New repository secret, בשם `OZER_SYNC_TOKEN`, ולהדביק את הטוקן.

בלי הסוד התהליך רק מציג אזהרה ולא משנה כלום באפליקציות.

## מה העוזר (ozer-ishi-android) צריך

- אותו שלב ב-`.github/workflows` שלו. היום שבעת קבצי החישוב אצלו זהים לגרסה כאן, כך שהבדיקה עוברת בלי שינוי בקוד.
- כשמשנים שם אחד מהקבצים האלה - לשנות כאן ולסנכרן, ולא רק בעוזר.
- `Updater` בעוזר: כדאי להעביר גם אותו ל-Handler שנוצר בשימוש הראשון, כמו באפליקציות הנלוות, כדי שיהיה אפשר לבדוק אותו ב-JVM.
- `LinkContractTest` באפליקציות מחזיק את רשימת המתודות שהעוזר קורא להן. כשהעוזר מתחיל לקרוא למתודה חדשה, מוסיפים אותה לרשימה באפליקציה המתאימה.
