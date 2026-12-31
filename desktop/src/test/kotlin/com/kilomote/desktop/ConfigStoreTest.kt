package com.kilomote.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ConfigStoreTest {

    private fun tempStore(): ConfigStore {
        val dir = Files.createTempDirectory("kilomote-test")
        return ConfigStore(dir.resolve("config.json"))
    }

    @Test
    fun addsSelectsUpdatesAndRemovesTvs() {
        val store = tempStore()
        val first = store.addTv("", "192.168.1.50", "key-1", "AA:BB:CC:DD:EE:01")
        val second = store.addTv("Bedroom", "192.168.1.51", "key-2")

        assertEquals(2, store.snapshot().tvs.size)
        assertEquals(second.id, store.snapshot().activeId)
        assertEquals("LG TV", first.name)
        assertEquals("key-1", first.clientKey)

        store.selectTv(first.id)
        assertEquals(first.id, store.snapshot().activeId)

        store.updateTv(second.id, "Living room", "192.168.1.52", "AA:BB:CC:DD:EE:02")
        val updated = store.snapshot().tvs.first { it.id == second.id }
        assertEquals("Living room", updated.name)
        assertEquals("192.168.1.52", updated.ip)
        assertEquals("AA:BB:CC:DD:EE:02", updated.mac)

        store.removeTv(second.id)
        assertNull(store.snapshot().tvs.firstOrNull { it.id == second.id })
        assertEquals(first.id, store.snapshot().activeId)
    }

    @Test
    fun updatesKeysAndMergesMacAddressesByIp() {
        val store = tempStore()
        val tv = store.addTv("TV", "192.168.1.50", "old-key", "AA:BB:CC:DD:EE:01")
        assertTrue(store.setKeyForIp(tv.ip, "new-key"))
        assertTrue(store.setMacsForIp(tv.ip, listOf("aa:bb:cc:dd:ee:01", "AA:BB:CC:DD:EE:02")))
        val saved = store.snapshot().tvs.single()
        assertEquals("new-key", saved.clientKey)
        assertEquals("AA:BB:CC:DD:EE:01, AA:BB:CC:DD:EE:02", saved.mac)
    }

    @Test
    fun persistsConfigurationAcrossStoreInstances() {
        val file = Files.createTempDirectory("kilomote-test").resolve("config.json")
        val store = ConfigStore(file)
        store.setLightTheme(true)
        store.setTouchpadDefault(true)
        store.setAlwaysOnTop(true)
        val tv = store.addTv("Living room", "192.168.1.50", "secret-key", "AA:BB:CC:DD:EE:01", "udn-1")
        store.setShortcuts(tv.id, listOf(Shortcut("netflix", "Netflix"), Shortcut("youtube", "YouTube")))

        val reloaded = ConfigStore(file).snapshot()
        assertTrue(reloaded.lightTheme)
        assertTrue(reloaded.touchpadDefault)
        assertTrue(reloaded.alwaysOnTop)
        assertEquals(tv.id, reloaded.activeId)
        assertEquals(tv, reloaded.tvs.single())
        assertEquals(listOf("Netflix", "YouTube"), reloaded.shortcuts.map { it.label })
        assertNotNull(reloaded.shortcutsByTv[tv.id])
    }
}
