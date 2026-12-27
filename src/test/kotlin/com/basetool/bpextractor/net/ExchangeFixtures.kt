package com.basetool.bpextractor.net

/** Loads a valid request or response from the Basetool conformance suite. */
internal fun exchangeFixture(folder: String, name: String): String =
    requireNotNull(ExchangeClient::class.java.getResource("/exchange-v1/examples/$folder/valid/$name.json")).readText()
