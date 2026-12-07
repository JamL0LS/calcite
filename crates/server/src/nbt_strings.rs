use calcite_nbt::Oversized;

use crate::log;

const FAILED: &str = "Failed to write NBT String";

pub fn report(oversized: &[Oversized]) {
    for string in oversized {
        log::error(&format!("{FAILED}\n{}", string.exception()));
    }
}

pub fn report_from_io(oversized: &[Oversized]) {
    for string in oversized {
        log::error_from(log::IO_THREAD, &format!("{FAILED}\n{}", string.exception()));
    }
}
