use calcite_ai::{RaiderView, WitchView};

use super::world::World;

#[derive(Default)]
pub struct Coven {
    pub joined: bool,
    pub active: bool,
    pub over: bool,
    pub center: [i32; 3],
    pub village: bool,
    pub heal_cooldown: i32,
    pub may_attack: bool,
}

impl RaiderView for World {
    fn has_active_raid(&self) -> bool {
        self.hunt.coven.joined && self.hunt.coven.active
    }

    fn raid_over(&self) -> bool {
        self.hunt.coven.over
    }

    fn raid_center(&self) -> Option<[i32; 3]> {
        self.hunt.coven.joined.then_some(self.hunt.coven.center)
    }

    fn in_village(&self, _block: [i32; 3]) -> bool {
        self.hunt.coven.village
    }

    fn recruit_nearby_raiders(&mut self) {}

    fn cannot_pick_up_banner(&self) -> bool {
        true
    }

    fn raid_banners(&self) -> Vec<i32> {
        Vec::new()
    }

    fn create_path_to_item(&mut self, _item: i32) -> bool {
        false
    }

    fn follow_banner_path(&mut self, _speed: f64) {}

    fn banner_path_done(&self) -> bool {
        true
    }

    fn item_present(&self, _item: i32) -> bool {
        false
    }

    fn item_within(&self, _item: i32, _distance: f64) -> bool {
        false
    }

    fn pick_up_banner(&mut self, _item: i32) {}

    fn raid_lost(&self) -> bool {
        false
    }

    fn raider_alive(&self) -> bool {
        true
    }

    fn set_celebrating(&mut self, _celebrating: bool) {}

    fn muted(&self) -> bool {
        true
    }

    fn riding_vehicle(&self) -> bool {
        false
    }

    fn play_celebrate_sound(&mut self) {}

    fn random_home(&mut self, _radius: i32, _visited: &[[i32; 3]]) -> Option<[i32; 3]> {
        None
    }

    fn bb_width(&self) -> f32 {
        0.6
    }
}

impl WitchView for World {
    fn heal_cooldown(&self) -> i32 {
        self.hunt.coven.heal_cooldown
    }

    fn set_heal_cooldown(&mut self, ticks: i32) {
        self.hunt.coven.heal_cooldown = ticks;
    }

    fn may_attack_players(&self) -> bool {
        self.hunt.coven.may_attack
    }
}
