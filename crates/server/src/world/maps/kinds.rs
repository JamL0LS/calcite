use std::sync::LazyLock;

use calcite_data::entry_id;

const REGISTRY: &str = "minecraft:map_decoration_type";

pub struct DecorationKinds {
    pub player: u32,
    pub player_off_map: u32,
    pub player_off_limits: u32,
    pub frame: u32,
}

static KINDS: LazyLock<DecorationKinds> = LazyLock::new(|| DecorationKinds {
    player: kind("minecraft:player"),
    player_off_map: kind("minecraft:player_off_map"),
    player_off_limits: kind("minecraft:player_off_limits"),
    frame: kind("minecraft:frame"),
});

impl DecorationKinds {
    pub fn get() -> &'static DecorationKinds {
        &KINDS
    }
}

pub fn kind(name: &str) -> u32 {
    entry_id(REGISTRY, name).unwrap_or_else(|| panic!("{name} is a map decoration type"))
}
