use calcite_ai::brain::{Activity, Schedule};
use calcite_data::env_ids;

use super::Level;

impl Level {
    pub fn scheduled_activity(&self, schedule: Schedule, pos: [f64; 3]) -> Activity {
        let attribute = match schedule {
            Schedule::Villager => env_ids::VILLAGER_ACTIVITY,
            Schedule::BabyVillager => env_ids::BABY_VILLAGER_ACTIVITY,
        };
        Activity::named(self.attribute(attribute, pos).activity()).unwrap_or(Activity::Idle)
    }
}
