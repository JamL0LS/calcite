use calcite_data::Direction;
use calcite_items::ItemStack;
use calcite_physics::BlockHitResult;

use crate::game::entities::tick::Effect;
use crate::game::entities::{Behavior, Entity, projectile_owner, vibration_source};
use crate::world::game_events::Source;

pub struct BlockImpact {
    pub pos: [i32; 3],
    pub face: Direction,
    pub location: [f64; 3],
    pub position: [f64; 3],
    pub kind: usize,
    pub source: Source,
    pub owner: Option<u128>,
    pub on_fire: bool,
    pub speed: f64,
    pub arrow: Option<ItemStack>,
    pub can_break: Option<calcite_items::Value>,
}

pub fn block_impact(entity: &Entity, hit: &BlockHitResult) -> Effect {
    let [x, y, z] = entity.body.delta;
    let (arrow, can_break) = match &entity.behavior {
        Behavior::Arrow(arrow) => (Some(arrow.item.clone()), arrow.can_break.clone()),
        Behavior::Projectile(projectile) => (None, projectile.can_break.clone()),
        _ => (None, None),
    };
    Effect::StrikeBlock(Box::new(BlockImpact {
        pos: hit.pos,
        face: hit.direction,
        location: hit.location,
        position: entity.body.position,
        kind: entity.kind,
        source: vibration_source(entity),
        owner: projectile_owner(entity),
        on_fire: entity.on_fire(),
        speed: (x * x + y * y + z * z).sqrt(),
        arrow,
        can_break,
    }))
}
