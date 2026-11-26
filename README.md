# RIO Agent (Java, Android 8+ / tested target: Android 16)

وكيل لمعالجة الحقول في RIO RISE. يُبنى على مراحل؛ لا مرحلة تُعتبر ناجحة قبل اختبارها على الجهاز.

- المرحلة 1 (الحالية): واجهة تشغيل/إيقاف وحالة الوكيل + التقاط الشاشة عبر MediaProjection + خدمة Accessibility للمس.
- لا توجد مكتبات خارجية. البناء: JDK 17 + Gradle 8.9 (`gradle assembleDebug`) أو GitHub Actions.
- لم تُختبر هذه النسخة على جهاز بعد.
