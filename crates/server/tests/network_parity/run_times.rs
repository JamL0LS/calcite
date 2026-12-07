use calcite_nbt::{Accounter, Tag, read_any, write_any};

use super::normalize::hex;

pub const RUN_TIMES_MASKED: &str = "system_chat run times masked";

pub fn masked_run_times(chat: &[u8]) -> Option<String> {
    let mut tag = read_any(chat, &mut Accounter::unlimited()).ok()??;
    let Tag::Compound(compound) = &mut tag else {
        return None;
    };
    let Some(Tag::String(text)) = compound.get_mut("text") else {
        return None;
    };
    let masked = mask_millis(text)?;
    *text = masked;
    let mut encoded = Vec::new();
    write_any(Some(&tag), &mut encoded);
    Some(format!("{RUN_TIMES_MASKED} {}", hex(&encoded)))
}

fn mask_millis(text: &str) -> Option<String> {
    let reports = text.contains(" passed! ") || text.contains(" failed! ");
    if !reports || !text.contains("ms") {
        return None;
    }
    let chars: Vec<char> = text.chars().collect();
    let mut out = String::new();
    let mut masked = false;
    let mut index = 0;
    while index < chars.len() {
        let start = index;
        while index < chars.len() && chars[index].is_ascii_digit() {
            index += 1;
        }
        if index > start {
            let unit = chars.get(index..index + 2) == Some(&['m', 's'][..]);
            let after_space_or_paren = start > 0 && matches!(chars[start - 1], ' ' | '(');
            if unit && after_space_or_paren {
                out.push('N');
                masked = true;
            } else {
                out.extend(&chars[start..index]);
            }
            continue;
        }
        out.push(chars[index]);
        index += 1;
    }
    masked.then_some(out)
}
