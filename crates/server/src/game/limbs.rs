use super::Game;
use super::entities::{ENTITY_DIE, game_event};

impl Game {
    pub(super) fn is_limb(&self, level: usize, id: i32) -> bool {
        self.entities[level].limb(id).is_some()
    }

    pub(super) fn kill_limb(&mut self, level: usize, id: i32) {
        let Some(limb) = self.entities[level].limb_mut(id) else {
            return;
        };
        limb.removed = true;
        let (position, event) = (limb.body.position, game_event(limb, ENTITY_DIE));
        self.apply_entity_effects(level, id, position, vec![event]);
    }

    pub(super) fn settle_limb(&mut self, level: usize, id: i32) {
        if let Some(position) = self.entities[level].limb(id).map(|limb| limb.body.position) {
            self.entities[level].move_limb(id, position);
        }
    }
}
