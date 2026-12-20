package com.zyl.spacecleaner.engine

import com.zyl.spacecleaner.data.AndroidStorageBridge
import com.zyl.spacecleaner.model.FileKind
import com.zyl.spacecleaner.model.JunkCategory
import com.zyl.spacecleaner.util.Formatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StorageScannerTest {
  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun formattersProduceReadableSizesAndKinds() {
    assertEquals("0 B", Formatters.formatBytes(0))
    assertEquals("512 B", Formatters.formatBytes(512))
    assertEquals("2 KB", Formatters.formatBytes(2048))
    assertEquals("1.5 MB", Formatters.formatBytes((1.5 * 1024 * 1024).toLong()))
    assertEquals("2.00 GB", Formatters.formatBytes(2L * 1024 * 1024 * 1024))
    assertEquals(FileKind.VIDEO, Formatters.classifyFileKind("trip_2026.MP4"))
    assertEquals(FileKind.APK, Formatters.classifyFileKind("installer.apk"))
    assertEquals(FileKind.ARCHIVE, Formatters.classifyFileKind("backup.7z"))
  }

  @Test
  fun safetyRulesNeverMarkProtectedDatabasesAsJunk() {
    val root = tempFolder.newFolder("storage")
    val wechatDir = File(root, "Tencent/MicroMsg/user123").apply { mkdirs() }
    val dbFile = File(wechatDir, "EnMicroMsg.db").apply { writeBytes(ByteArray(2048)) }
    val walFile = File(wechatDir, "EnMicroMsg.db-wal").apply { writeBytes(ByteArray(1024)) }
    val nomedia = File(wechatDir, ".nomedia").apply { writeText("") }

    assertNull(SafetyRules.classifyJunk(dbFile, root.absolutePath))
    assertNull(SafetyRules.classifyJunk(walFile, root.absolutePath))
    assertNull(SafetyRules.classifyJunk(nomedia, root.absolutePath))
  }

  @Test
  fun safetyRulesClassifyJunkAndOldDownloadsAccurately() {
    val root = tempFolder.newFolder("storage2")
    val now = 1_800_000_000_000L

    val thumbCache = File(root, "DCIM/.thumbnails/.thumbdata4--1967290299").apply {
      parentFile!!.mkdirs()
      writeBytes(ByteArray(4096))
    }
    val apk = File(root, "Download/demo.apk").apply {
      parentFile!!.mkdirs()
      writeBytes(ByteArray(4096))
    }
    val oldDownload = File(root, "Download/archive_old.zip").apply {
      writeBytes(ByteArray(2 * 1024 * 1024))
      setLastModified(now - 45L * 24 * 60 * 60 * 1000)
    }
    val freshDownload = File(root, "Download/recent_doc.pdf").apply {
      writeBytes(ByteArray(2 * 1024 * 1024))
      setLastModified(now - 2L * 24 * 60 * 60 * 1000)
    }
    val socialImg = File(root, "Pictures/WeiXin/mmexport123.jpg").apply {
      parentFile!!.mkdirs()
      writeBytes(ByteArray(1024))
    }

    assertEquals(JunkCategory.TEMP_AND_LOGS, SafetyRules.classifyJunk(thumbCache, root.absolutePath, now)?.first)
    assertEquals(JunkCategory.APK_INSTALLERS, SafetyRules.classifyJunk(apk, root.absolutePath, now)?.first)
    assertEquals(JunkCategory.OLD_DOWNLOADS, SafetyRules.classifyJunk(oldDownload, root.absolutePath, now)?.first)
    assertNull(SafetyRules.classifyJunk(freshDownload, root.absolutePath, now))
    assertEquals(JunkCategory.SOCIAL_CACHE, SafetyRules.classifyJunk(socialImg, root.absolutePath, now)?.first)
  }

  @Test
  fun duplicateEngineDetectsExactMatchesAndPrioritizesCameraOriginal() = runTest {
    val root = tempFolder.newFolder("dup_root")
    val cameraDir = File(root, "DCIM/Camera").apply { mkdirs() }
    val downloadDir = File(root, "Download").apply { mkdirs() }

    val payload = ByteArray(150 * 1024) { (it % 251).toByte() }
    val modifiedPayload = payload.copyOf().also { it[75_000] = (it[75_000].toInt() xor 0xFF).toByte() }

    val cameraOriginal = File(cameraDir, "IMG_001.jpg").apply {
      writeBytes(payload)
      setLastModified(1_700_000_050_000L)
    }
    val downloadCopy = File(downloadDir, "IMG_001_copy.jpg").apply {
      writeBytes(payload)
      setLastModified(1_700_000_010_000L) // 即使修改时间更早，DCIM/Camera 仍应排第一位保留
    }
    val sameSizeDifferentMid = File(downloadDir, "IMG_001_diff.jpg").apply {
      writeBytes(modifiedPayload)
    }

    val engine = DuplicateHashEngine(minFileSizeBytes = 100 * 1024L)
    val groups = engine.findDuplicates(
      candidateFiles = listOf(cameraOriginal, downloadCopy, sameSizeDifferentMid),
      rootPath = root.absolutePath,
    )

    assertEquals(1, groups.size)
    val group = groups.first()
    assertEquals(2, group.files.size)
    assertEquals(cameraOriginal.absolutePath, group.primaryFile.path)
    assertEquals(downloadCopy.absolutePath, group.redundantFiles.single().path)
    assertEquals(payload.size.toLong(), group.reclaimableBytes)
  }

  @Test
  fun fullScanAndSafeDeleteRespectRootAndEmptyDirGuards() = runTest {
    val root = tempFolder.newFolder("scan_root")
    val outsideFile = tempFolder.newFile("outside_secret.txt").apply { writeText("do not delete") }

    // Protected system empty dir (should NOT appear in EMPTY_FOLDERS)
    File(root, "DCIM").mkdirs()
    // Cleanable custom empty dir
    val junkEmptyDir = File(root, "OldUnusedAppDir").apply { mkdirs() }
    // Non-empty dir
    val docsDir = File(root, "Documents").apply { mkdirs() }
    val importantDoc = File(docsDir, "notes.txt").apply { writeText("keep me") }
    // Temp file + large file
    val logFile = File(root, "logs/crash.log").apply {
      parentFile!!.mkdirs()
      writeBytes(ByteArray(4096))
    }
    val largeVideo = File(root, "Movies/clip.mp4").apply {
      parentFile!!.mkdirs()
      writeBytes(ByteArray(2 * 1024 * 1024))
    }

    val scanner = StorageScanner(
      duplicateEngine = DuplicateHashEngine(minFileSizeBytes = 100 * 1024L),
      apkInspector = { "已安装(可删)" },
      largeFileThresholdBytes = 1024 * 1024L, // 测试用 1 MB 阈值
    )

    val result = scanner.scan(root)

    assertEquals(3, result.totalScannedFiles)
    assertEquals(1, result.largeFiles.size)
    assertEquals(largeVideo.absolutePath, result.largeFiles.first().path)

    val emptyGroup = result.junkGroups.first { it.category == JunkCategory.EMPTY_FOLDERS }
    assertTrue(emptyGroup.items.any { it.path == junkEmptyDir.absolutePath })
    assertFalse(emptyGroup.items.any { it.name == "DCIM" })

    val tempGroup = result.junkGroups.first { it.category == JunkCategory.TEMP_AND_LOGS }
    assertTrue(tempGroup.items.any { it.path == logFile.absolutePath })

    // 目录大小统计验证
    assertNotNull(result.directorySizes[root.absolutePath])
    assertTrue((result.directorySizes[File(root, "Movies").absolutePath] ?: 0L) == 2L * 1024 * 1024)

    // 测试安全删除：允许删 root 内的 logFile 与空目录，拒绝删除 root 外部文件和有内容的 Documents 目录
    val outcome = scanner.deleteFiles(
      paths = listOf(
        logFile.absolutePath,
        junkEmptyDir.absolutePath,
        outsideFile.absolutePath,
        docsDir.absolutePath,
      ),
      rootDir = root,
    )

    assertEquals(2, outcome.deletedCount)
    assertEquals(2, outcome.failedCount)
    assertEquals(4096L, outcome.freedBytes)
    assertFalse(logFile.exists())
    assertFalse(junkEmptyDir.exists())
    assertTrue(outsideFile.exists())
    assertTrue(docsDir.exists())
    assertTrue(importantDoc.exists())
  }

  @Test
  fun mimeResolutionAndRelativePrimaryPathWorkForDirectOpenAndLocate() {
    assertEquals("video/mp4", AndroidStorageBridge.resolveMimeType("vacation.MP4"))
    assertEquals("image/webp", AndroidStorageBridge.resolveMimeType("sticker.webp"))
    assertEquals("application/vnd.android.package-archive", AndroidStorageBridge.resolveMimeType("app.apk"))
    assertEquals("text/plain", AndroidStorageBridge.resolveMimeType("crash.log"))
    assertEquals("*/*", AndroidStorageBridge.resolveMimeType("unknownfile"))

    assertEquals(
      "",
      AndroidStorageBridge.computeRelativePrimaryPath("/storage/emulated/0", "/storage/emulated/0"),
    )
    assertEquals(
      "DCIM/Camera",
      AndroidStorageBridge.computeRelativePrimaryPath("/storage/emulated/0/DCIM/Camera", "/storage/emulated/0"),
    )
    assertEquals(
      "Download/WeiXin",
      AndroidStorageBridge.computeRelativePrimaryPath("/storage/emulated/0/Download/WeiXin/", "/storage/emulated/0"),
    )
  }
}
