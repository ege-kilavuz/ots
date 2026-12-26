package com.example.proje.platform

/**
 * Görsel baytlarını en fazla [maxDimension] piksel kenarına küçültüp JPEG
 * olarak sıkıştırır. Girdi çözülemezse ya da platform desteklemiyorsa null
 * döner; çağıran taraf özgün baytları kullanabilir.
 */
expect fun compressJpeg(bytes: ByteArray, maxDimension: Int, quality: Int): ByteArray?
