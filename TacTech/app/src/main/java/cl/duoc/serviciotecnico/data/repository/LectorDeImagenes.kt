package cl.duoc.serviciotecnico.data.repository

/**
 * Lee una foto guardada en el telefono (por su uri) y la entrega como JPEG reducido, lista para
 * subir; null si el archivo ya no existe. Es una funcion para que la sincronizacion no dependa
 * de Android: en las pruebas se usa una falsa.
 */
typealias LectorDeImagenes = suspend (uri: String) -> ByteArray?
