package com.basetool.bpextractor.ui

import java.io.File
import java.net.URI
import java.net.URLDecoder

/** What the picker selects: an existing directory, or a (possibly new) file to save. */
enum class PickerMode { FOLDER, SAVE_FILE }

/** Sortable list columns (`REDESIGN_IMPLEMENTATION.md` §10): name, size, last-modified. */
enum class PickerSortKey { NAME, SIZE, MODIFIED }

/** One row in the browser, with the metadata the sortable columns render. */
data class PickerEntry(
    val file: File,
    val isDirectory: Boolean,
    /** File size in bytes (0 for directories — the size column shows the folder tag instead). */
    val size: Long = 0,
    /** Last-modified epoch millis (0 if unknown). */
    val modified: Long = 0,
)

/** Result of listing a directory. [Denied] = it couldn't be read (no access / gone). */
sealed interface Listing {
    data class Ok(val entries: List<PickerEntry>) : Listing
    data object Denied : Listing
}

/** A request to open the picker (held in app state); [onConfirm] gets the chosen absolute path. */
data class PickerRequest(
    val mode: PickerMode,
    val title: String,
    val confirmLabel: String,
    val initialPath: String,
    val extension: String = "json",
    val onConfirm: (String) -> Unit,
)

/**
 * Read-only listing of what to show inside [dir] for [mode]:
 * - `null` [dir]: the drive roots;
 * - FOLDER: sub-directories plus all files;
 * - SAVE_FILE: sub-directories plus files ending in `.[extension]`.
 *
 * Hidden entries are skipped; directories sort first, then by name case-insensitively. Returns
 * [Listing.Denied] when the directory cannot be enumerated; never throws.
 */
fun listChildren(dir: File?, mode: PickerMode, extension: String): Listing {
    if (dir == null) {
        return Listing.Ok(File.listRoots().orEmpty().map { PickerEntry(it, isDirectory = true) })
    }
    val children = dir.listFiles() ?: return Listing.Denied
    val ext = extension.removePrefix(".").lowercase()
    val entries = children.asSequence()
        .filterNot { it.isHidden }
        .filter { f -> f.isDirectory || mode == PickerMode.FOLDER || matchesExtension(f.name, ext) }
        .map { PickerEntry(it, it.isDirectory, if (it.isDirectory) 0 else it.length(), it.lastModified()) }
        .toList()
    return Listing.Ok(sortEntries(entries, PickerSortKey.NAME, ascending = true))
}

private fun matchesExtension(name: String, extLower: String): Boolean =
    extLower.isEmpty() || name.lowercase().endsWith(".$extLower")

/** Sort [entries] directories-first, then by [key] in the given direction (§10 sortable list). */
fun sortEntries(entries: List<PickerEntry>, key: PickerSortKey, ascending: Boolean): List<PickerEntry> {
    val comparator: Comparator<PickerEntry> = when (key) {
        PickerSortKey.NAME -> compareBy { it.file.name.lowercase() }
        PickerSortKey.SIZE -> compareBy { it.size }
        PickerSortKey.MODIFIED -> compareBy { it.modified }
    }
    val directed = if (ascending) comparator else comparator.reversed()
    return entries.sortedWith(compareByDescending<PickerEntry> { it.isDirectory }.then(directed))
}

/** Append `.[extension]` to [name] unless it already ends with it (case-insensitive). */
fun ensureExtension(name: String, extension: String): String {
    val ext = extension.removePrefix(".")
    if (ext.isEmpty()) return name
    return if (name.lowercase().endsWith(".${ext.lowercase()}")) name else "$name.$ext"
}

/**
 * Whether [name] is a legal Windows file name for the SAVE footer validation: non-blank and free
 * of the reserved characters `\ / : * ? " < > |`.
 */
fun isValidFileName(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed.isNotEmpty() && trimmed.none { it in "\\/:*?\"<>|" }
}

/** The breadcrumb chain of [dir], root-first (e.g. `C:\ › Users › greluc`); empty for null. */
fun parentChain(dir: File?): List<File> {
    val chain = ArrayDeque<File>()
    var cursor = dir
    while (cursor != null) {
        chain.addFirst(cursor)
        cursor = cursor.parentFile
    }
    return chain.toList()
}

/** Directory to open in, derived from a pre-filled [path] (null = show drive roots). */
fun initialDirectory(path: String, mode: PickerMode): File? {
    val trimmed = path.trim()
    if (trimmed.isEmpty()) return null
    val f = File(trimmed)
    return when (mode) {
        PickerMode.FOLDER -> when {
            f.isDirectory -> f
            f.parentFile?.isDirectory == true -> f.parentFile
            else -> null
        }
        PickerMode.SAVE_FILE -> f.parentFile?.takeIf { it.isDirectory } ?: f.takeIf { it.isDirectory }
    }
}

/** Filename to pre-fill in SAVE mode: the last segment of [path], or [default] if none. */
fun initialFileName(path: String, default: String): String =
    File(path.trim()).name.ifBlank { default }

/** Result of resolving a typed/pasted path: a target [dir] (null = roots) + optional [fileName]. */
data class TypedPath(val dir: File?, val fileName: String?)

/**
 * Resolves typed or pasted [text] ([normalizePathInput]) into a target directory and, in SAVE_FILE
 * mode, a filename; relative input resolves against [base]. Returns `dir == null` for empty input and
 * `null` when no existing directory results; a file path resolves to its parent. Read-only.
 */
fun resolveTypedPath(text: String, mode: PickerMode, base: File? = null): TypedPath? {
    val raw = normalizePathInput(text)
    if (raw.isEmpty()) return TypedPath(null, null)
    val typed = File(raw)
    val f = when {
        typed.isAbsolute -> typed
        base != null && isPlainRelative(raw) -> File(base, raw)
        else -> typed
    }
    return when {
        f.isDirectory -> TypedPath(tidyDir(f), null)
        f.parentFile?.isDirectory == true ->
            TypedPath(tidyDir(f.parentFile), if (mode == PickerMode.SAVE_FILE && f.name.isNotBlank()) f.name else null)
        else -> null
    }
}

/**
 * Normalizes raw path-bar input for [File]: first non-blank line, surrounding quotes, `file:` URIs,
 * `~`, `%VAR%` variables (unknown ones stay literal) and a bare drive letter (`C:` to `C:\`).
 */
internal fun normalizePathInput(text: String, env: (String) -> String? = System::getenv): String {
    var s = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: return ""
    s = s.removeSurrounding("\"").removeSurrounding("'").trim()
    if (s.startsWith("file:", ignoreCase = true)) s = fileUriToPath(s)
    if (s == "~") {
        s = System.getProperty("user.home")
    } else if (s.startsWith("~\\") || s.startsWith("~/")) {
        s = System.getProperty("user.home") + s.substring(1)
    }
    s = ENV_VAR.replace(s) { m -> env(m.groupValues[1]) ?: m.value }
    if (DRIVE_ONLY.matches(s)) s += "\\"
    return s.trim()
}

private val ENV_VAR = Regex("%([^%]+)%")
private val DRIVE_ONLY = Regex("[A-Za-z]:")

/** `file:` URI -> filesystem path; tolerates UNC authorities and unencoded characters. */
private fun fileUriToPath(uri: String): String {
    runCatching { File(URI(uri)).path }.getOrNull()?.let { return it }
    val body = uri.substring("file:".length)
    val decoded = runCatching { URLDecoder.decode(body.replace("+", "%2B"), Charsets.UTF_8) }.getOrDefault(body)
    return when {
        decoded.startsWith("//") && !decoded.startsWith("///") -> "\\\\" + decoded.removePrefix("//")
        else -> decoded.trimStart('/')
    }
}

/** True when [path] has no drive prefix and no leading separator — i.e. relative to the current dir. */
private fun isPlainRelative(path: String): Boolean =
    !path.startsWith("\\") && !path.startsWith("/") && !(path.length >= 2 && path[1] == ':')

/** Absolute form of [f] for clean breadcrumbs; canonicalized only when `.`/`..` segments remain. */
private fun tidyDir(f: File?): File? {
    val abs = f?.absoluteFile ?: return null
    val hasDots = abs.path.split('\\', '/').any { it == "." || it == ".." }
    return if (hasDots) runCatching { abs.canonicalFile }.getOrDefault(abs) else abs
}
