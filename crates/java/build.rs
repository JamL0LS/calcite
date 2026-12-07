use std::env;
use std::path::{Path, PathBuf};
use std::process::Command;

use calcite_vanilla::Vanilla;

const EXTRACTOR: &str = "build/CharacterNames.java";
const OUTPUT: &str = "character_names.txt";

fn main() {
    let manifest_dir = PathBuf::from(env::var("CARGO_MANIFEST_DIR").expect("cargo sets CARGO_MANIFEST_DIR"));
    let out_dir = PathBuf::from(env::var("OUT_DIR").expect("cargo sets OUT_DIR"));
    let vanilla = Vanilla::locate(&manifest_dir);
    let source = manifest_dir.join(EXTRACTOR);
    let status = Command::new(vanilla.java())
        .arg(&source)
        .arg(Path::new(&out_dir).join(OUTPUT))
        .current_dir(&out_dir)
        .status()
        .unwrap_or_else(|error| panic!("cannot start java for {EXTRACTOR}: {error}"));
    assert!(status.success(), "{EXTRACTOR} failed with {status}");
    println!("cargo::rerun-if-changed={}", source.display());
}
