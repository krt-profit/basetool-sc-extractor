package com.basetool.bpextractor.config

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Round-trips the non-secret app config through a throwaway dir (never the install dir). */
class AppConfigStoreTest {

    private lateinit var dir: File

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("bpext-config-test").toFile()
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun writeFailureIsObservableAndDoesNotReplaceAnUnreadableFile() {
        val path = File(dir, "config.json")
        assertTrue(path.mkdir())
        val store = AppConfigStore(dir)
        assertFalse(store.save(AppConfig()))
        assertEquals(SettingsProblem.WRITE, store.problem.value)
        assertTrue(path.isDirectory)
    }

    @Test
    fun damagedSettingsArePreservedWithoutReplacingAnOlderBackup() {
        val store = AppConfigStore(dir)
        val file = File(dir, "config.json")
        for (index in 0..1) {
            file.writeText("broken $index")
            assertEquals(AppConfig(), store.load())
            assertEquals(SettingsProblem.CORRUPT, store.problem.value)
            store.acknowledge(SettingsProblem.CORRUPT)
            assertEquals(AppConfig(), store.load())
            assertNull(store.problem.value)
            assertTrue(store.save(AppConfig(consentGiven = true)))
        }
        assertEquals("broken 0", File(dir, "config.json.bak").readText())
        assertEquals("broken 1", File(dir, "config.json.bak.1").readText())
    }

    @Test
    fun returnsDefaultsWhenMissing() {
        val config = AppConfigStore(dir).load()
        assertEquals(AppConfig.DEFAULT_INGEST_BASE_URL, config.ingestBaseUrl)
        assertFalse(config.consentGiven)
    }

    @Test
    fun savesAndReloads() {
        val store = AppConfigStore(dir)
        store.save(AppConfig(ingestBaseUrl = "https://ingest.example", consentGiven = true))
        assertTrue(File(dir, "config.json").isFile)

        val reloaded = AppConfigStore(dir).load()
        assertEquals("https://ingest.example", reloaded.ingestBaseUrl)
        assertTrue(reloaded.consentGiven)
    }

    @Test
    fun fallsBackToDefaultsOnCorruptFile() {
        File(dir, "config.json").writeText("{ not valid json")
        val config = AppConfigStore(dir).load()
        assertEquals(AppConfig.DEFAULT_INGEST_BASE_URL, config.ingestBaseUrl)
    }

    @Test
    fun remembersTheLastChannelFolderAndDefaultsToNull() {
        assertNull(AppConfigStore(dir).load().lastChannelFolder)

        val store = AppConfigStore(dir)
        store.save(store.load().copy(lastChannelFolder = """D:\SC\LIVE"""))

        assertEquals("""D:\SC\LIVE""", AppConfigStore(dir).load().lastChannelFolder)
    }

    @Test
    fun aLaterWriterKeepsWhatAnEarlierOneStored() {
        val blueprintSide = AppConfigStore(dir)
        blueprintSide.save(blueprintSide.load().copy(lastChannelFolder = """D:\SC\LIVE"""))

        val sendSide = AppConfigStore(dir)
        sendSide.save(sendSide.load().copy(consentGiven = true))

        val reloaded = AppConfigStore(dir).load()
        assertEquals("""D:\SC\LIVE""", reloaded.lastChannelFolder)
        assertTrue(reloaded.consentGiven)
    }

    @Test
    fun anOlderConfigWithoutTheFieldStillLoads() {
        File(dir, "config.json").writeText("""{"ingestBaseUrl":"https://ingest.example","consentGiven":true}""")
        val config = AppConfigStore(dir).load()
        assertEquals("https://ingest.example", config.ingestBaseUrl)
        assertTrue(config.consentGiven)
        assertNull(config.lastChannelFolder)
    }
}
