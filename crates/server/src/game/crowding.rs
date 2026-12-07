use super::Game;
use super::entities::pushing::Pushee;

impl Game {
    pub(in crate::game) fn player_pushees(&self, level: usize) -> Vec<Pushee> {
        let store = &self.entities[level];
        self.shared.world.levels[level].chunk_reads.muted(|| {
            self.in_game()
                .filter(|(_, player)| player.level_index() == level)
                .map(|(_, player)| player.pushee(&self.shared, &self.scoreboard, store))
                .collect()
        })
    }

    pub(in crate::game) fn push_member(&mut self, level: usize, id: i32, impulse: [f64; 3]) {
        if let Some(connection) = self.entities[level].player_connection(id) {
            if let Some(player) = self.player_mut(connection) {
                player.push(impulse);
            }
            return;
        }
        self.entities[level].push(id, impulse);
    }

    pub(in crate::game) fn sync_member_velocity(&mut self, level: usize, id: i32) {
        if let Some(connection) = self.entities[level].player_connection(id) {
            if let Some(player) = self.player_mut(connection) {
                player.sync_velocity();
            }
            return;
        }
        if let Some(entity) = self.entities[level].get_mut(id) {
            entity.sync_velocity = true;
        }
    }

    pub(in crate::game) fn pull_member(&mut self, level: usize, id: i32, delta: [f64; 3]) {
        if self.entities[level].player_connection(id).is_some() {
            return;
        }
        if let Some(entity) = self.entities[level].get_mut(id) {
            entity.body.delta = delta;
        }
    }
}
