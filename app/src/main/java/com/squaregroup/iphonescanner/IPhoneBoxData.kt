package com.squaregroup.iphonescanner

data class IPhoneBoxData(
    val model: String?,
    val capacity: String?,
    val color: String?,
    val modelNumber: String? = null,
    val partNumber: String? = null,
    val serial: String? = null,
    val imei: String? = null,
    val imei2: String? = null,
    val eid: String? = null,
    val upc: String? = null
)