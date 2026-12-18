package com.pocketvcr

import com.pocketvcr.core.platform.storage.CopiesDirectory
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

private const val BackupRules = "mobile/android/res/xml/backup_rules.xml"
private const val ExtractionRules = "mobile/android/res/xml/data_extraction_rules.xml"

/**
 * Fails when a backup rules file lets the tapes' copies in: one copy can pass Auto Backup's 25 MB
 * limit and keep the whole app out of cloud backup, and on another phone the launch sweep deletes it.
 */
class AndroidBackupRulesTest {
  private val root = repositoryRoot()

  @Test
  fun fullBackupContent_excludesCopies() {
    val rules = parse(BackupRules).documentElement

    assertTrue(rules.excludesCopies(), "$BackupRules backs up $CopiesDirectory/")
  }

  @Test
  fun cloudBackup_andDeviceTransfer_excludeCopies() {
    val rules = parse(ExtractionRules).documentElement

    listOf("cloud-backup", "device-transfer").forEach { section ->
      val element = rules.children(section).single()
      assertTrue(element.excludesCopies(), "$ExtractionRules $section keeps $CopiesDirectory/")
    }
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
