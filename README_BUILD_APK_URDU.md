# Master Printers — APK Build (Mobile / GitHub Actions)

یہ project GitHub Actions کے ذریعے APK build کرنے کے لیے تیار کیا گیا ہے۔

## موبائل سے استعمال
1. GitHub repository کھولیں۔
2. اس ZIP کو extract کرکے اس کے اندر کے تمام files/folders repository کی `main` branch میں upload کریں۔ صرف ZIP upload کرنے سے build نہیں ہوگا۔
3. GitHub میں **Actions** tab کھولیں۔
4. **Build Master Printers APK** workflow منتخب کریں۔
5. **Run workflow** دبائیں (یا main پر files push ہونے کے بعد خودکار build چل جائے گا)۔
6. مکمل ہونے پر run کھولیں، نیچے **Artifacts** میں `master-printers-debug-apk` ڈاؤن لوڈ کریں۔
7. ZIP artifact extract کریں؛ اس میں APK ہوگی۔ Android میں اسے کھول کر install کریں۔

نوٹ: یہ debug APK ہے، Play Store release نہیں۔ Firebase / backend features کی مکمل فعالیت کے لیے متعلقہ Firebase project configuration اور rules درست ہونا ضروری ہیں۔
