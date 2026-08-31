package com.example.myapp

import com.example.myapp.data.SopLocalStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SopLocalStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun emptyStoreHasNoDocument() {
        val store = SopLocalStore(temporaryFolder.root)
        assertFalse(store.hasDocument())
        assertNull(store.read())
    }

    @Test
    fun savedDocumentCanBeReadWithoutOriginalFile() {
        val store = SopLocalStore(temporaryFolder.root)
        store.save("# 生活 SOP\n\n## 早晨", "生活SOP-v0.1.md")

        assertTrue(store.hasDocument())
        assertEquals("生活SOP-v0.1.md", store.read()?.displayName)
        assertEquals("# 生活 SOP\n\n## 早晨", store.read()?.markdown)
    }

    @Test
    fun unsafeDisplayNameIsFlattened() {
        val store = SopLocalStore(temporaryFolder.root)
        store.save("# SOP", "生活\nSOP.md")
        assertEquals("生活 SOP.md", store.read()?.displayName)
    }
}
