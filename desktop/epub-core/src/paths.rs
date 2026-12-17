/// Resolves `href` (relative to the file at `base_file_path`) to a full zip path plus optional anchor.
pub fn resolve(base_file_path: &str, href: &str) -> (String, Option<String>) {
    let (raw, anchor) = match href.split_once('#') {
        Some((p, a)) => (p, (!a.is_empty()).then(|| a.to_string())),
        None => (href, None),
    };
    let decoded = percent_decode(raw).unwrap_or_else(|| raw.to_string());
    let base_dir = base_file_path.rsplit_once('/').map(|(d, _)| d).unwrap_or("");
    let joined = match decoded.strip_prefix('/') {
        Some(rest) => rest.to_string(),
        None if base_dir.is_empty() => decoded,
        None => format!("{base_dir}/{decoded}"),
    };
    let mut parts: Vec<&str> = Vec::new();
    for seg in joined.split('/') {
        match seg {
            "" | "." => {}
            ".." => {
                parts.pop();
            }
            s => parts.push(s),
        }
    }
    (parts.join("/"), anchor)
}

/// Decodes `%XX` escapes; None when an escape is malformed or the result is not UTF-8.
fn percent_decode(s: &str) -> Option<String> {
    let bytes = s.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' {
            let hex = s.get(i + 1..i + 3)?;
            out.push(u8::from_str_radix(hex, 16).ok()?);
            i += 3;
        } else {
            out.push(bytes[i]);
            i += 1;
        }
    }
    String::from_utf8(out).ok()
}
