package dev.androne.aurabox.protocol

fun hex(text: String): ByteArray = text.split(" ").map { it.toInt(16).toByte() }.toByteArray()
