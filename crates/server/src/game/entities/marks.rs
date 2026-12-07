use super::entity::{Behavior, Entity};
use super::mob;

const MAX_TAGS: usize = 1024;

impl Entity {
    pub fn is_alive(&self) -> bool {
        !self.removed
            && match &self.behavior {
                Behavior::Mob(_) => mob::health(&self.data) > 0.0,
                _ => true,
            }
    }

    pub fn add_tag(&mut self, tag: &str) -> bool {
        if self.tags.len() >= MAX_TAGS || self.tags.contains(tag) {
            return false;
        }
        self.tags.push(tag.to_owned());
        true
    }

    pub fn remove_tag(&mut self, tag: &str) -> bool {
        let removed = self.tags.remove(tag);
        if removed {
            super::tag_index::note_tag_loss(tag);
        }
        removed
    }
}
