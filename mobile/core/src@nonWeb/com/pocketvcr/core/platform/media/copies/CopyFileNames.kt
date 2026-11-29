package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.platform.storage.FileExtensions

internal const val CopyExtension = ".${FileExtensions.Mp4}"
private const val AsideMark = ".part"
internal const val CopyKeyLength = 16
private const val FnvOffset = -3750763034362895579L
private const val FnvPrime = 1099511628211L

/**
 * `<key>-<stamp>.mp4`, the key as a 64-bit FNV-1a hash in 16 hex digits, since a key can hold a path.
 */
internal fun copyFileName(
  key: VideoKey,
  stamp: String,
): String = "${keyPrefix(key)}-$stamp$CopyExtension"

/**
 * Names a copy `<key>-<stamp>.part.mp4` until it is whole. filmstrip reads a file back once written, and
 * AVFoundation opens a file by its extension, so on iOS a `.mp4.part` copy was refused as unreadable.
 */
internal fun asideFileName(copy: String): String = copy.removeSuffix(CopyExtension) + AsideMark + CopyExtension

internal enum class CopyFileKind { Whole, Aside }

/**
 * Gives null for a file no copy is read from, which a sweep takes, including the old aside name
 * `<key>-<stamp>.mp4.part`.
 */
internal fun copyFileKind(name: String): CopyFileKind? =
  when {
    name.length <= CopyKeyLength || name[CopyKeyLength] != '-' || !name.endsWith(CopyExtension) -> null
    name.endsWith(AsideMark + CopyExtension) -> CopyFileKind.Aside
    else -> CopyFileKind.Whole
  }

internal fun keyPrefix(key: VideoKey): String {
  var hash = FnvOffset
  for (byte in key.value.encodeToByteArray()) hash = (hash xor (byte.toLong() and 0xff)) * FnvPrime
  return hash.toULong().toString(radix = 16).padStart(CopyKeyLength, '0')
}
