use std::fmt::Write;
use std::path::{Path, PathBuf};

use crate::network::datapack_entries;
use crate::read_json;

const REGISTRY: &str = "minecraft:predicate";
const PARAMETER_BOUND: [&str; 2] = ["minecraft:match_tool", "minecraft:match_block"];

pub fn generate(resources: &Path, out: &mut String) -> PathBuf {
    let dir = resources.join("data/minecraft/predicate");
    let names = datapack_entries(&dir, REGISTRY);
    for name in &names {
        let file = name.trim_start_matches("minecraft:");
        let condition = read_json(&dir.join(format!("{file}.json")));
        let kind = condition
            .get("type")
            .and_then(|kind| kind.as_str())
            .unwrap_or_else(|| panic!("predicate {name} is not a single condition"));
        assert!(
            PARAMETER_BOUND.contains(&kind),
            "predicate {name} is a {kind} condition, which entity selectors would have to evaluate"
        );
    }
    writeln!(out, "pub static PREDICATES: &[&str] = &{names:?};").unwrap();
    dir
}
