package com.example.data

enum class WeldCategory(
    val code: String,
    val labelAr: String,
    val shortLabelAr: String
) {
    MANUFACTURER(
        code = "MANUFACTURER",
        labelAr = "لحام مصنع مؤكد",
        shortLabelAr = "لحام مصنع"
    ),
    EXTERNAL(
        code = "EXTERNAL",
        labelAr = "لحام خارجي مؤكد",
        shortLabelAr = "لحام خارجي"
    ),
    UNCERTAIN(
        code = "UNCERTAIN",
        labelAr = "غير متحقق / غير مؤكد",
        shortLabelAr = "غير مؤكد"
    );

    companion object {
        fun fromCode(code: String?): WeldCategory {
            return entries.firstOrNull { it.name == code || it.code == code } ?: UNCERTAIN
        }
    }
}

enum class DatasetSplit(val code: String, val labelAr: String) {
    TRAINING("TRAINING", "مجموعة تدريب"),
    VALIDATION("VALIDATION", "مجموعة تحقق"),
    PENDING_REVIEW("PENDING_REVIEW", "بانتظار مراجعة");

    companion object {
        fun fromCode(code: String?): DatasetSplit {
            return entries.firstOrNull { it.name == code || it.code == code } ?: PENDING_REVIEW
        }
    }
}

enum class AnalysisMode(val code: String, val labelAr: String) {
    DATA_COLLECTION_ONLY(
        code = "DATA_COLLECTION",
        labelAr = "جمع بيانات مرجعية فقط"
    ),
    VISUAL_SIMILARITY(
        code = "VISUAL_SIMILARITY",
        labelAr = "مقارنة تشابه بصري (دون نموذج مدرّب)"
    ),
    TRAINED_TFLITE(
        code = "TRAINED_TFLITE",
        labelAr = "تصنيف بنموذج TensorFlow Lite معتمد"
    );

    companion object {
        fun fromCode(code: String?): AnalysisMode {
            return entries.firstOrNull { it.name == code || it.code == code } ?: DATA_COLLECTION_ONLY
        }
    }
}

enum class InspectionActionType(val code: String, val labelAr: String) {
    REGISTER("REGISTER", "تسجيل عينة مرجعية"),
    EDIT("EDIT", "تعديل بيانات العينة"),
    AI_ANALYSIS("AI_ANALYSIS", "تحليل بصري / ذكاء اصطناعي"),
    CLASSIFICATION_CORRECTION("CLASSIFICATION_CORRECTION", "تصحيح تصنيف معتمد"),
    PDF_EXPORT("PDF_EXPORT", "تصدير تقرير PDF"),
    MODEL_IMPORT("MODEL_IMPORT", "استيراد نموذج TFLite"),
    BACKUP_EXPORT("BACKUP_EXPORT", "تصدير نسخة احتياطية"),
    BACKUP_RESTORE("BACKUP_RESTORE", "استعادة نسخة احتياطية"),
    DATASET_EXPORT("DATASET_EXPORT", "تصدير بيانات التدريب");

    companion object {
        fun fromCode(code: String?): InspectionActionType {
            return entries.firstOrNull { it.name == code || it.code == code } ?: EDIT
        }
    }
}

enum class ThemeMode(val code: String, val labelAr: String) {
    SYSTEM("SYSTEM", "تلقائي"),
    LIGHT("LIGHT", "فاتح"),
    DARK("DARK", "داكن");

    companion object {
        fun fromCode(code: String?): ThemeMode {
            return entries.firstOrNull { it.name == code || it.code == code } ?: LIGHT
        }
    }
}

data class DashboardStats(
    val totalSamples: Int = 0,
    val manufacturerCount: Int = 0,
    val externalCount: Int = 0,
    val uncertainCount: Int = 0,
    val trainingReadyCount: Int = 0,
    val validationCount: Int = 0,
    val totalHistoryEvents: Int = 0,
    val storageUsedBytes: Long = 0L
)
