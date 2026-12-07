use std::collections::HashMap;

use serde_json::{Map, Value};

use crate::{number, object};

pub fn registry_ids(registries: &Map<String, Value>, registry: &str) -> HashMap<String, u32> {
    let entries = object(
        &object(
            registries
                .get(registry)
                .unwrap_or_else(|| panic!("registries.json lacks {registry}")),
            registry,
        )["entries"],
        registry,
    );
    entries
        .iter()
        .map(|(name, entry)| (name.clone(), number(&entry["protocol_id"], name) as u32))
        .collect()
}

pub fn id(ids: &HashMap<String, u32>, name: &str) -> u32 {
    *ids.get(name)
        .unwrap_or_else(|| panic!("{name} is not registered"))
}
