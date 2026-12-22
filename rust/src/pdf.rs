//! PDF impreso desde Claude: une renglones, junta letras separadas y marca Tú/Claude por la sangría.
use pdf_extract::{output_doc, Document, MediaBox, OutputDev, OutputError, Transform};

struct Linea { pagina: u32, x: f64, fin: f64, y: f64, alto: f64, t: String }

#[derive(Default)]
struct Lector { pagina: u32, ancho: f64, lineas: Vec<Linea> }

impl OutputDev for Lector {
    fn begin_page(&mut self, n: u32, m: &MediaBox, _: Option<(f64, f64, f64, f64)>) -> Result<(), OutputError> {
        self.pagina = n;
        self.ancho = m.urx - m.llx;
        Ok(())
    }
    fn output_character(&mut self, trm: &Transform, width: f64, _: f64, font_size: f64, c: &str) -> Result<(), OutputError> {
        let alto = font_size * (trm.m11 * trm.m22 - trm.m12 * trm.m21).abs().sqrt();
        let (x, y) = (trm.m31, trm.m32);
        let fin = x + width * alto;
        match self.lineas.last_mut() {
            Some(l) if l.pagina == self.pagina && (l.y - y).abs() < alto * 0.5 && x > l.fin - alto => {
                if x > l.fin + alto * 0.15 && !l.t.ends_with(' ') && c != " " { l.t.push(' '); }
                l.t.push_str(c);
                l.fin = fin;
            }
            _ => {
                if !c.trim().is_empty() {
                    self.lineas.push(Linea { pagina: self.pagina, x, fin, y, alto, t: c.to_string() });
                }
            }
        }
        Ok(())
    }
    fn end_page(&mut self) -> Result<(), OutputError> { Ok(()) }
    fn begin_word(&mut self) -> Result<(), OutputError> { Ok(()) }
    fn end_word(&mut self) -> Result<(), OutputError> { Ok(()) }
    fn end_line(&mut self) -> Result<(), OutputError> { Ok(()) }
}

/// "C o n s u m o   d e" -> "Consumo de" (solo con 4 letras sueltas seguidas o más).
fn juntar(l: &str) -> String {
    fn cerrar(tramo: &mut Vec<&str>, out: &mut Vec<String>) {
        if tramo.iter().filter(|p| !p.is_empty()).count() >= 4 {
            let mut palabra = String::new();
            let mut vacios = 0;
            for p in tramo.iter() {
                if p.is_empty() { vacios += 1; continue; }
                if vacios > 0 && !palabra.is_empty() { palabra.push(' '); }
                vacios = 0;
                palabra.push_str(p);
            }
            out.push(palabra);
        } else {
            out.extend(tramo.iter().map(|p| p.to_string()));
        }
        tramo.clear();
    }
    let (mut out, mut tramo) = (Vec::new(), Vec::new());
    for p in l.split(' ') {
        if p.chars().count() <= 1 {
            tramo.push(p);
        } else {
            cerrar(&mut tramo, &mut out);
            out.push(p.to_string());
        }
    }
    cerrar(&mut tramo, &mut out);
    out.join(" ")
}

pub fn texto(b: &[u8]) -> Result<String, String> {
    let doc = Document::load_mem(b).map_err(|e| e.to_string())?;
    let mut l = Lector::default();
    output_doc(&doc, &mut l).map_err(|e| e.to_string())?;

    // Los mensajes del usuario van corridos a la derecha.
    let margen = l.lineas.iter().map(|x| x.x).fold(f64::MAX, f64::min);
    let corte = margen + l.ancho * 0.15;
    let hay_turnos = l.lineas.iter().any(|x| x.x > corte) && l.lineas.iter().any(|x| x.x <= corte);
    let borde = |yo: bool| l.lineas.iter().filter(|x| (x.x > corte) == yo).map(|x| x.fin).fold(0.0, f64::max);
    let bordes = [borde(false), borde(true)];

    let mut out = String::new();
    let mut antes: Option<&Linea> = None;
    for x in &l.lineas {
        let yo = x.x > corte;
        let t = juntar(x.t.trim());
        let cambia = hay_turnos && antes.map_or(true, |a| (a.x > corte) != yo);
        if cambia {
            out.push_str(if yo { "\n\nTú:\n\n" } else { "\n\nClaude:\n\n" });
        } else if let Some(a) = antes {
            let salto = a.y - x.y;
            let llena = a.fin > bordes[yo as usize] - l.ancho * 0.12;
            if a.pagina == x.pagina && salto > x.alto * 1.8 { out.push_str("\n\n"); }
            else if llena { out.push(' '); }
            else { out.push('\n'); }
        }
        out.push_str(&t);
        antes = Some(x);
    }
    Ok(out.trim().to_string())
}
