// Copyright 2026 Max97k
// SPDX-License-Identifier: MIT
package com.watchmymoney.logic

object TimeProvider {
    var currentTimeMillisProvider: () -> Long = { System.currentTimeMillis() }

    fun currentTimeMillis(): Long = currentTimeMillisProvider()
}
