pub const DEFAULT_NAMESPACE: &str = "minecraft";
const SEPARATOR: char = ':';

pub fn parse(text: &str) -> Option<String> {
    read(text).ok()
}

pub fn read(text: &str) -> Result<String, String> {
    let (namespace, path) = match text.split_once(SEPARATOR) {
        Some(("", path)) => (DEFAULT_NAMESPACE, path),
        Some(parts) => parts,
        None => (DEFAULT_NAMESPACE, text),
    };
    from_namespace_and_path(namespace, path)
}

pub fn from_namespace_and_path(namespace: &str, path: &str) -> Result<String, String> {
    if !valid_namespace(namespace) {
        return Err(escape_java(&format!(
            "Non [a-z0-9_.-] character in namespace of identifier: {namespace}{SEPARATOR}{path}"
        )));
    }
    if !valid_path(path) {
        return Err(escape_java(&format!(
            "Non [a-z0-9/._-] character in path of location: {namespace}{SEPARATOR}{path}"
        )));
    }
    Ok(format!("{namespace}{SEPARATOR}{path}"))
}

fn escape_java(text: &str) -> String {
    let mut out = String::with_capacity(text.len());
    for c in text.chars() {
        match c {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\u{8}' => out.push_str("\\b"),
            '\n' => out.push_str("\\n"),
            '\t' => out.push_str("\\t"),
            '\u{c}' => out.push_str("\\f"),
            '\r' => out.push_str("\\r"),
            ' '..='\u{7f}' => out.push(c),
            _ => {
                let mut units = [0; 2];
                for unit in c.encode_utf16(&mut units) {
                    out.push_str(&format!("\\u{unit:04X}"));
                }
            }
        }
    }
    out
}

pub fn valid_namespace(namespace: &str) -> bool {
    namespace != ".."
        && namespace
            .bytes()
            .all(|byte| matches!(byte, b'_' | b'-' | b'a'..=b'z' | b'0'..=b'9' | b'.'))
}

pub fn valid_path(path: &str) -> bool {
    path.bytes()
        .all(|byte| matches!(byte, b'_' | b'-' | b'a'..=b'z' | b'0'..=b'9' | b'.' | b'/'))
}
