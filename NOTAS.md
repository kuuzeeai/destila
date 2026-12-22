# Destila
App Android: recibe PDF/HTML por Compartir y lo pasa a .md (menos tokens).
- rust/src/lib.rs: conversión (JNI). app/: Compose Material 3 Expressive.
- APK: Actions publica un Release en cada push.
- Enlaces claude.ai/share: Enlace.kt los abre en WebView y extrae los mensajes . Extrae turnos haciendo scroll (arreglado 22 dic: solo salían mis mensajes), sin probar.
- Estado: primera versión, sin probar.
- 22 dic: build no arrancó (cuenta: pagos/límite de Actions en repo privado). Repo pasado a público (22 dic).
- 22 dic: resultado como visor de Claude (Visor.kt: markdown, barra X/</>/copiar/guardar/más). Sin probar.
- 22 dic: paleta fija blanco/azul (sin color dinámico), sin título, carga tapa la WebView. Sin probar.
- 22 dic: arreglado enlace que repetía mensajes (mezcla por mensaje en Enlace.kt). Sin probar en celular.
- 22 dic: enlace quita líneas de herramientas (eso causaba respuesta duplicada). Sin probar.
- 22 dic: probado con un enlace: mensajes completos, sin duplicados ni líneas de herramientas. Pendiente opcional: marcar adjuntos (fotos/videos).
- 22 dic: impresora "Destila" (Impresora.kt, PrintService) para Imprimir desde Claude; filtro de herramientas también en PDF. Sin probar. PDF no marca Tú/Claude.
- 22 dic: impresora probada, sale completa. Enlace repetía una respuesta por la línea "Memoria actualizada…" (filtro agregado, sin probar).
- 22 dic: rust/src/pdf.rs une renglones, junta letras separadas y marca Tú/Claude. Sin compilar ni probar.
- 22 dic: PDF probado bien (Tú/Claude, renglones, letras). Enlace perdía la última respuesta ("Mensaje contraído"): ahora toca "Mostrar más" antes de copiar. Sin probar.
- 22 dic: probado, enlace ya trae la última respuesta; PDF y enlace salen completos. No marca nombres de adjuntos en el enlace.
