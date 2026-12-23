package com.vidayretiroconh.jubimusica.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

/**
 * Acceso a la carpeta que el usuario eligió para su música (Storage Access Framework).
 * Se usa DocumentsContract directo: es más rápido y confiable que DocumentFile.
 */
object Saf {
    data class Hijo(val nombre: String, val uri: Uri, val mime: String) {
        val esCarpeta get() = mime == Document.MIME_TYPE_DIR
    }

    fun raiz(tree: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    /** Lo que hay dentro de una carpeta. Si el permiso se perdió o la carpeta ya no existe, regresa vacío (nunca truena). */
    fun hijos(cr: ContentResolver, tree: Uri, dir: Uri): List<Hijo> = try { hijosSinCuidado(cr, tree, dir) } catch (e: Exception) { emptyList() }

    private fun hijosSinCuidado(cr: ContentResolver, tree: Uri, dir: Uri): List<Hijo> {
        val hijosUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(dir))
        val salida = mutableListOf<Hijo>()
        cr.query(
            hijosUri,
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                salida += Hijo(
                    nombre = c.getString(1) ?: "",
                    uri = DocumentsContract.buildDocumentUriUsingTree(tree, id),
                    mime = c.getString(2) ?: "",
                )
            }
        }
        return salida
    }

    fun buscar(cr: ContentResolver, tree: Uri, dir: Uri, nombre: String): Hijo? =
        hijos(cr, tree, dir).firstOrNull { it.nombre == nombre }

    fun carpeta(cr: ContentResolver, tree: Uri, dir: Uri, nombre: String): Uri {
        buscar(cr, tree, dir, nombre)?.takeIf { it.esCarpeta }?.let { return it.uri }
        return DocumentsContract.createDocument(cr, dir, Document.MIME_TYPE_DIR, nombre)
            ?: error("No se pudo crear la carpeta $nombre")
    }

    fun crearCarpetaNueva(cr: ContentResolver, dir: Uri, nombre: String): Uri =
        DocumentsContract.createDocument(cr, dir, Document.MIME_TYPE_DIR, nombre)
            ?: error("No se pudo crear la carpeta $nombre")

    /** Crea (o reemplaza) un archivo y le escribe los bytes. Devuelve su uri. */
    fun escribir(cr: ContentResolver, tree: Uri, dir: Uri, nombre: String, bytes: ByteArray): Uri {
        val uri = buscar(cr, tree, dir, nombre)?.uri ?: crearArchivo(cr, dir, nombre)
        cr.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("No se pudo escribir $nombre")
        return uri
    }

    fun crearArchivo(cr: ContentResolver, dir: Uri, nombre: String): Uri =
        DocumentsContract.createDocument(cr, dir, "application/octet-stream", nombre)
            ?: error("No se pudo crear $nombre")

    fun leerTexto(cr: ContentResolver, uri: Uri): String? = runCatching {
        cr.openInputStream(uri)?.use { it.bufferedReader().readText() }
    }.getOrNull()

    fun borrar(cr: ContentResolver, uri: Uri): Boolean =
        runCatching { DocumentsContract.deleteDocument(cr, uri) }.getOrDefault(false)
}
