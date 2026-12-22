// Acorta sin cambiar el sentido. Nunca toca código ni compara entre mensajes.
use std::collections::HashSet;

const MULETILLAS: [&str; 5] = ["Bueno, ", "Pues, ", "Pues ", "Entonces, ", "O sea, "];

fn emoji(c: char) -> bool {
    matches!(c as u32, 0x1F300..=0x1FAFF | 0x2600..=0x27BF | 0xFE0F | 0x200D)
}

// Quita "que que"; respeta números, sí/no y todo lo separado por puntuación.
fn sin_repetidas(l: &str) -> String {
    let mut out: Vec<&str> = Vec::new();
    for p in l.split(' ') {
        if let Some(a) = out.last() {
            let b = p.trim_end_matches(|c: char| ".,;:!?".contains(c)).to_lowercase();
            if !b.is_empty() && a.to_lowercase() == b && b.chars().all(char::is_alphabetic)
                && !["no", "sí", "si", "muy", "más"].contains(&b.as_str()) {
                out.pop();
            }
        }
        out.push(p);
    }
    out.join(" ")
}

pub fn compactar(t: &str) -> String {
    let mut out = String::with_capacity(t.len());
    let mut vistas = HashSet::new();
    let mut codigo = false;
    for l in t.lines() {
        let marca = l.trim_start().starts_with("```");
        if marca { codigo = !codigo; }
        if codigo || marca || l.starts_with("    ") || l.starts_with('|') {
            out.push_str(l);
            out.push('\n');
            continue;
        }
        if l == "Tú:" || l == "Claude:" { vistas.clear(); }
        let sangria = &l[..l.len() - l.trim_start().len()];
        let mut s: String = l.trim().chars().filter(|c| !emoji(*c)).collect();
        for m in MULETILLAS {
            if let Some(r) = s.strip_prefix(m) {
                let mut c = r.chars();
                s = c.next().map(|p| p.to_uppercase().chain(c).collect()).unwrap_or_default();
            }
        }
        let s = sin_repetidas(&s);
        // Líneas largas idénticas dentro del mismo mensaje.
        if s.chars().count() > 30 && !vistas.insert(s.to_lowercase()) { continue; }
        // Sin líneas vacías: cada mensaje ya empieza con "Tú:" o "Claude:".
        if s.is_empty() { continue; }
        out.push_str(sangria);
        out.push_str(&s);
        out.push('\n');
    }
    out.trim().to_string()
}

#[cfg(test)]
mod pruebas {
    #[test]
    fn respeta_sentido() {
        let t = "Tú:\nBueno, quiero que que funcione\nno no 5 5\nClaude:\nquiero que funcione\n```\na a\n```";
        assert_eq!(super::compactar(t), "Tú:\nQuiero que funcione\nno no 5 5\nClaude:\nquiero que funcione\n```\na a\n```");
    }
}
