# R8 : réduction et obscurcissement du code de la version publiée (exigé par Google Play :
# « Obscurcissement » du code DEX au moins 25 %). Le code de l'app, AndroidX, Compose et Kotlin sont
# obscurcis ; les bibliothèques qui lisent leur propre code par réflexion ou par du code natif
# gardent leurs noms ci-dessous.

# Lignes de code lisibles dans les rapports de plantage de la Play Console (avec le fichier de
# correspondance mapping.txt, joint automatiquement à l'AAB).
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# SDK Anthropic (OkHttp + Jackson) : les classes de messages sont lues par réflexion.
-keep class com.anthropic.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.* <fields>;
    @com.fasterxml.jackson.annotation.* <methods>;
}
-dontwarn com.anthropic.**
-dontwarn com.fasterxml.jackson.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**

# PdfBox-Android (polices, filtres, chiffrement) et décodeur JPEG 2000.
-keep class com.tom_roush.** { *; }
-keep class com.gemalto.jp2.** { *; }
-dontwarn com.tom_roush.**
-dontwarn com.gemalto.jp2.**

# Tesseract et Leptonica : méthodes natives (JNI).
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
