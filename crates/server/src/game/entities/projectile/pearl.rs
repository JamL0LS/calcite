use calcite_random::RandomSource;

use super::state;
use crate::game::entities::Entity;
use crate::game::play::chunk_of;

pub const PEARL_TICKET_RADIUS: u8 = 2;
const PORTAL_PARTICLES: usize = 32;

pub fn pearl_ticket_due(entity: &mut Entity, before: [f64; 3]) -> bool {
    let moved = chunk_of(before) != chunk_of(entity.body.position);
    let projectile = state(entity);
    projectile.ticket_timer -= 1;
    projectile.ticket_timer <= 0 || moved
}

pub(super) fn draw_portal_particles(entity: &mut Entity) {
    for _ in 0..PORTAL_PARTICLES {
        entity.random.next_double();
        entity.random.next_gaussian();
        entity.random.next_gaussian();
    }
}
