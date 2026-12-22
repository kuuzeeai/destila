mod compactar;

use jni::objects::{JByteArray, JClass};
use jni::sys::jstring;
use jni::JNIEnv;

fn herramienta(l: &str) -> bool {
    let l = l.trim_start();
    if l.starts_with("Set up for this session") || l.starts_with("Termux: ") || l.starts_with("Memoria actualizada, ") { return true; }
    let verbo = ["Se usaron ", "Se usó ", "Se ejecutaron ", "Se ejecutó ", "Se cargaron ", "Se cargó ", "Ejecutó ", "Leyó ", "Usó "];
    let cosa = ["herramienta", "comando", "memoria"];
    l.chars().count() < 120 && verbo.iter().any(|v| l.starts_with(v)) && cosa.iter().any(|c| l.contains(c))
}

fn limpiar(t: &str) -> String {
    let mut out = String::with_capacity(t.len());
    let (mut vacias, mut codigo) = (0, false);
    for l in t.lines() {
        let l = l.trim_end();
        if l.trim_start().starts_with("```") { codigo = !codigo; }
        if l.is_empty() {
            vacias += 1;
            if vacias > 1 && !codigo { continue; }
        } else {
            vacias = 0;
            if l.contains(";base64,") { continue; }
        }
        let mut l = l;
        if !codigo {
            // Líneas de proceso y marcas de título: solo gastan tokens.
            if herramienta(l) { continue; }
            let sin = l.trim_start_matches('#');
            if sin.len() < l.len() && sin.starts_with(' ') { l = sin.trim_start(); }
        }
        out.push_str(l);
        out.push('\n');
    }
    out.trim().to_string()
}

fn convertir(b: &[u8]) -> Result<String, String> {
    let texto = if b.starts_with(b"%PDF") {
        pdf_extract::extract_text_from_mem(b).map_err(|e| e.to_string())?
    } else {
        let s = String::from_utf8_lossy(b);
        let inicio: String = s.chars().take(2000).collect::<String>().to_lowercase();
        if ["<!doctype html", "<html", "<body", "<div"].iter().any(|m| inicio.contains(m)) {
            htmd::HtmlToMarkdown::builder()
                .skip_tags(vec!["head", "script", "style", "svg", "img", "nav", "button", "noscript", "iframe"])
                .build()
                .convert(&s)
                .map_err(|e| e.to_string())?
        } else {
            s.into_owned()
        }
    };
    let t = limpiar(&texto);
    if t.is_empty() { Err("No encontré texto (¿son solo imágenes?)".into()) } else { Ok(t) }
}

/// Primer carácter: '0' = texto correcto, '1' = mensaje de error.
#[no_mangle]
pub extern "system" fn Java_com_kuuzeeai_destila_Nativo_convertir(
    mut env: JNIEnv, _c: JClass, datos: JByteArray,
) -> jstring {
    let r = env.convert_byte_array(&datos).map_err(|e| e.to_string()).and_then(|b| {
        std::panic::catch_unwind(|| convertir(&b))
            .unwrap_or_else(|_| Err("No pude leer este archivo".into()))
    });
    let s = match r { Ok(t) => format!("0{t}"), Err(e) => format!("1{e}") };
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_kuuzeeai_destila_Nativo_compactar(
    mut env: JNIEnv, _c: JClass, datos: JByteArray,
) -> jstring {
    let t = env.convert_byte_array(&datos).unwrap_or_default();
    let s = compactar::compactar(&String::from_utf8_lossy(&t));
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}
