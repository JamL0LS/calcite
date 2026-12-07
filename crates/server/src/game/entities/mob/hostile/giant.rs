use super::super::voice::{Voice, sound_id};

pub const GIANT: &str = "minecraft:giant";

pub fn voice(voice: Voice) -> Option<u32> {
    let name = match voice {
        Voice::Hurt => "minecraft:entity.hostile.hurt",
        Voice::Death => "minecraft:entity.hostile.death",
        Voice::Ambient | Voice::Step | Voice::Eat => return None,
    };
    Some(sound_id(name))
}

pub fn walk_target_value(level: &dyn crate::game::spawning::SpawnView, block: [i32; 3]) -> f32 {
    level.pathfinding_cost_from_light(block)
}
