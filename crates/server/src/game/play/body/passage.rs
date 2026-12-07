use super::Body;
use crate::physics::{Movement, final_movements, record_movement};

impl Body {
    pub(super) fn record_movement(&mut self, movement: Movement) {
        record_movement(&mut self.movements, movement);
    }

    pub fn clear_movements(&mut self) {
        self.movements.clear();
    }

    pub fn remove_latest_movement(&mut self) {
        self.movements.pop();
    }

    pub fn take_final_movements(&mut self, old: [f64; 3]) -> Vec<Movement> {
        final_movements(std::mem::take(&mut self.movements), old, self.position)
    }

    pub fn keep_final_movements(&mut self, movements: Vec<Movement>) {
        let mut spent = std::mem::replace(&mut self.final_movements, movements);
        if self.movements.capacity() == 0 {
            spent.clear();
            self.movements = spent;
        }
    }

    pub fn last_final_movements(&self) -> Vec<Movement> {
        self.final_movements.clone()
    }
}
