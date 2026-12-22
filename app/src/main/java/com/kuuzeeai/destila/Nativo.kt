package com.kuuzeeai.destila

object Nativo {
    init { System.loadLibrary("destila") }
    external fun convertir(datos: ByteArray): String
    external fun compactar(datos: ByteArray): String
}
