use std::path::{Path, PathBuf};

pub fn generate(resources: &Path) -> [PathBuf; 1] {
    [resources.join("data/minecraft/dimension_type")]
}
