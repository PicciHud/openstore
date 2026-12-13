package com.looker.droidify.compose.settings.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThirdPartyNoticesTest {

    private val notices =
        ApplicationProvider.getApplicationContext<Context>().readThirdPartyNotices()

    @Test
    fun `ships the full license texts`() {
        listOf(
            "Apache License\n                           Version 2.0, January 2004",
            "Mozilla Public License Version 2.0",
            "Permission is hereby granted, free of charge",
            "Redistribution and use in source and binary forms",
            "SIL OPEN FONT LICENSE Version 1.1",
        ).forEach { assertTrue(it, it in notices) }
    }

    @Test
    fun `names the copyright holders that MIT and BSD require`() {
        listOf(
            "Copyright (c) 2021 RikkaW",
            "Copyright (C) 2021 Thomas Wirth",
            "Jonathan Hedley",
            "Copyright (c) 2016 Michael Angstadt",
            "Copyright (c) 2012-2023, Michael Angstadt",
            "Werner Randelshofer",
            "Raffaello Giulietti",
            "Copyright 2011 The Roboto Flex Project Authors",
        ).forEach { assertTrue(it, it in notices) }
    }

    @Test
    fun `keeps the Apache NOTICE files`() {
        assertTrue("Apache FreeMarker" in notices)
        assertTrue("Copyright 2007-, Tatu Saloranta" in notices)
    }
}
