use std::io::{Error, ErrorKind};
use std::path::Path;

const OS_ERROR_SUFFIX: &str = " (os error ";

pub fn file_exception(path: &Path, error: &Error) -> String {
    let path = path.display();
    match error.kind() {
        ErrorKind::NotFound => format!("java.nio.file.NoSuchFileException: {path}"),
        ErrorKind::PermissionDenied => format!("java.nio.file.AccessDeniedException: {path}"),
        _ => {
            let text = error.to_string();
            let reason = text.split(OS_ERROR_SUFFIX).next().unwrap_or_default();
            format!("java.nio.file.FileSystemException: {path}: {reason}")
        }
    }
}
