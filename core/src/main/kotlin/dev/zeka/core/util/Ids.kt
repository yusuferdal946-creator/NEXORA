package dev.zeka.core.util

import java.util.UUID

object Ids {
    fun newId(): String = UUID.randomUUID().toString()
    fun new(prefix: String = ""): String = prefix + newId()
}
