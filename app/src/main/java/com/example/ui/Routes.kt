package com.example.ui

object Routes {
    const val DASHBOARD = "dashboard"
    const val SAMPLES = "samples"
    const val INSPECT = "inspect"
    const val AI_HUB = "ai_hub"
    const val TOOLS = "tools"
    const val REGISTER = "register"
    const val REGISTER_EDIT = "register?editId={editId}"
    const val SAMPLE_DETAIL = "sample_detail/{sampleId}"

    fun registerEdit(editId: Long): String = "register?editId=$editId"
    fun sampleDetail(sampleId: Long): String = "sample_detail/$sampleId"
}
