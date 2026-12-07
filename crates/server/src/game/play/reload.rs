use calcite_data::recipes;
use calcite_java::uuid::uuid_to_string;
use calcite_protocol::play;
use calcite_world::load_advancements;

use super::super::Shared;
use super::PlayListener;
use super::advancements::PlayerAdvancements;
use crate::log;

impl PlayListener {
    pub fn reload_advancements(&mut self, shared: &Shared) {
        let uuid = uuid_to_string(self.profile.id);
        self.advancements = match load_advancements(&shared.world.dir, &uuid) {
            Ok(file) => PlayerAdvancements::load(file),
            Err(error) => {
                log::error(&error.to_string());
                PlayerAdvancements::load(None)
            }
        };
    }

    pub fn reloaded_recipes(&self) -> Vec<Vec<u8>> {
        let mut packets = vec![play::update_recipes(&recipes().update_recipes)];
        packets.extend(self.recipe_book.initial_packets());
        packets
    }
}
