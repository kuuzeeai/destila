package com.kuuzeeai.destila

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrinterCapabilitiesInfo
import android.print.PrinterId
import android.print.PrinterInfo
import android.printservice.PrintJob
import android.printservice.PrintService
import android.printservice.PrinterDiscoverySession
import java.io.File
import kotlin.concurrent.thread

/** "Impresora" que entrega el PDF a la app para convertirlo. */
class Impresora : PrintService() {
    override fun onCreatePrinterDiscoverySession() = object : PrinterDiscoverySession() {
        override fun onStartPrinterDiscovery(priorityList: List<PrinterId>) {
            val id = generatePrinterId("destila")
            val capacidades = PrinterCapabilitiesInfo.Builder(id)
                .addMediaSize(PrintAttributes.MediaSize.ISO_A4, true)
                .addMediaSize(PrintAttributes.MediaSize.NA_LETTER, false)
                .addResolution(PrintAttributes.Resolution("r", "300 ppp", 300, 300), true)
                .setColorModes(PrintAttributes.COLOR_MODE_COLOR, PrintAttributes.COLOR_MODE_COLOR)
                .build()
            addPrinters(listOf(PrinterInfo.Builder(id, "Destila", PrinterInfo.STATUS_IDLE)
                .setCapabilities(capacidades).build()))
        }
        override fun onStopPrinterDiscovery() {}
        override fun onValidatePrinters(printerIds: List<PrinterId>) {}
        override fun onStartPrinterStateTracking(printerId: PrinterId) {}
        override fun onStopPrinterStateTracking(printerId: PrinterId) {}
        override fun onDestroy() {}
    }

    override fun onPrintJobQueued(printJob: PrintJob) {
        printJob.start()
        val datos = printJob.document.data ?: run { printJob.fail("Sin documento"); return }
        thread {
            val archivo = File(cacheDir, "conversacion.pdf")
            val ok = runCatching {
                ParcelFileDescriptor.AutoCloseInputStream(datos).use { e -> archivo.outputStream().use { e.copyTo(it) } }
            }.isSuccess
            mainExecutor.execute {
                if (ok) { printJob.complete(); entregar(archivo) } else printJob.fail("No pude leer el PDF")
            }
        }
    }

    override fun onRequestCancelPrintJob(printJob: PrintJob) { printJob.cancel() }

    // Android puede bloquear que se abra sola la app: queda el aviso para tocarlo.
    private fun entregar(archivo: File) {
        val abrir = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .putExtra(Intent.EXTRA_STREAM, Uri.fromFile(archivo))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val avisos = getSystemService(NotificationManager::class.java)
        avisos.createNotificationChannel(NotificationChannel("impresion", "Conversaciones", NotificationManager.IMPORTANCE_HIGH))
        avisos.notify(1, Notification.Builder(this, "impresion")
            .setSmallIcon(R.drawable.icono)
            .setContentTitle("Conversación lista")
            .setContentText("Toca para verla")
            .setContentIntent(PendingIntent.getActivity(this, 0, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setAutoCancel(true)
            .build())
        runCatching { startActivity(abrir) }
    }
}
