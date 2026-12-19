package com.pocketvcr

import com.pocketvcr.core.platform.storage.CopiesDirectory
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val BackupRules = "mobile/android/res/xml/backup_rules.xml"
private const val ExtractionRules = "mobile/android/res/xml/data_extraction_rules.xml"

/**
 * Fails when a cloud backup would take the tapes' copies, since one can pass Auto Backup's 25 MB limit
 * and keep the whole app out of the backup, or when a move to a new phone would leave them behind.
 */
class AndroidBackupRulesTest {
  private val root = repositoryRoot()

  @Test
  fun fullBackupContent_excludesCopies() {
    val rules = parse(BackupRules).documentElement

    assertTrue(rules.excludesCopies(), "$BackupRules backs up $CopiesDirectory/")
  }

  @Test
  fun cloudBackup_excludesCopies() {
    val section = parse(ExtractionRules).documentElement.children("cloud-backup").single()

    assertTrue(section.excludesCopies(), "$ExtractionRules backs up $CopiesDirectory/")
  }

  @Test
  fun deviceTransfer_takesCopies() {
    val section = parse(ExtractionRules).documentElement.children("device-transfer").single()

    assertFalse(section.excludesCopies(), "$ExtractionRules leaves $CopiesDirectory/ on the old phone")
  }

  private fun Element.excludesCopies(): Boolean =
    children("exclude").any {
      it.getAttribute("domain") == "file" && it.getAttribute("path").trimEnd('/') == CopiesDirectory
    }

  private fun Element.children(tag: String): List<Element> {
    val nodes = getElementsByTagName(tag)
    return (0 until nodes.length).map { nodes.item(it) as Element }.filter { it.parentNode == this }
  }

  private fun parse(path: String) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(root, path))
}
