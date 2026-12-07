use calcite_data::entity_data_ids::ABSTRACT_HORSE_DATA_ID_FLAGS;
use calcite_nbt::{Compound, Tag};
use calcite_protocol::play::EntityValue;

use super::super::combat::uuid_of;
use crate::game::entities::data::SynchedData;

pub const TAME: u8 = 2;
pub const BRED: u8 = 8;
pub const EATING: u8 = 16;
pub const STANDING: u8 = 32;
pub const OPEN_MOUTH: u8 = 64;
pub const MAX_TEMPER: i32 = 100;
const MOUTH_TICKS: i32 = 30;
const TAIL_TICKS: i32 = 8;
pub const STAND_TICKS: i32 = 20;
const EATING_TICKS: i32 = 50;
const STAND_RISE: f32 = 0.4;
const STAND_FALL: f32 = 0.6;
const STAND_STEP: f32 = 0.05;
const STAND_CUBE: f32 = 0.8;
const EATING_HAYSTACK: &str = "EatingHaystack";
const BRED_KEY: &str = "Bred";
const TEMPER: &str = "Temper";
const TAME_KEY: &str = "Tame";
const OWNER: &str = "Owner";

#[derive(Default)]
pub struct Steed {
    pub temper: i32,
    pub owner: Option<u128>,
    pub eating_counter: i32,
    pub mouth_counter: i32,
    pub stand_counter: i32,
    pub tail_counter: i32,
    pub stand_anim: f32,
    pub stand_anim_o: f32,
    pub items: Vec<Option<calcite_items::ItemStack>>,
    pub inventory_id: u32,
    pub gallop_counter: i32,
}

pub fn flag(data: &SynchedData, flag: u8) -> bool {
    data.byte(ABSTRACT_HORSE_DATA_ID_FLAGS) & flag != 0
}

pub fn set_flag(data: &mut SynchedData, flag: u8, on: bool) {
    let flags = data.byte(ABSTRACT_HORSE_DATA_ID_FLAGS);
    let flags = if on { flags | flag } else { flags & !flag };
    data.set(ABSTRACT_HORSE_DATA_ID_FLAGS, EntityValue::Byte(flags));
}

pub fn tamed(data: &SynchedData) -> bool {
    flag(data, TAME)
}

pub fn eating(data: &SynchedData) -> bool {
    flag(data, EATING)
}

pub fn standing(data: &SynchedData) -> bool {
    flag(data, STANDING)
}

impl Steed {
    pub fn modify_temper(&mut self, amount: i32, max: i32) -> i32 {
        self.temper = (self.temper + amount).clamp(0, max);
        self.temper
    }

    pub fn open_mouth(&mut self, data: &mut SynchedData) {
        self.mouth_counter = 1;
        set_flag(data, OPEN_MOUTH, true);
    }

    pub fn set_standing(&mut self, data: &mut SynchedData) {
        set_flag(data, EATING, false);
        set_flag(data, STANDING, true);
        self.stand_counter = STAND_TICKS;
    }

    pub fn clear_standing(&mut self, data: &mut SynchedData) {
        set_flag(data, STANDING, false);
        self.stand_counter = 0;
    }

    pub fn count_eating(&mut self, data: &mut SynchedData) {
        if !eating(data) {
            return;
        }
        self.eating_counter += 1;
        if self.eating_counter > EATING_TICKS {
            self.eating_counter = 0;
            set_flag(data, EATING, false);
        }
    }

    pub fn tick(&mut self, data: &mut SynchedData) {
        if self.mouth_counter > 0 {
            self.mouth_counter += 1;
            if self.mouth_counter > MOUTH_TICKS {
                self.mouth_counter = 0;
                set_flag(data, OPEN_MOUTH, false);
            }
        }
        if self.stand_counter > 0 {
            self.stand_counter -= 1;
            if self.stand_counter <= 0 {
                self.clear_standing(data);
            }
        }
        if self.tail_counter > 0 {
            self.tail_counter += 1;
            if self.tail_counter > TAIL_TICKS {
                self.tail_counter = 0;
            }
        }
        self.stand_anim_o = self.stand_anim;
        self.stand_anim = if standing(data) {
            (self.stand_anim + ((1.0 - self.stand_anim) * STAND_RISE + STAND_STEP)).min(1.0)
        } else {
            let anim = self.stand_anim;
            (anim + ((STAND_CUBE * anim * anim * anim - anim) * STAND_FALL - STAND_STEP)).max(0.0)
        };
    }

    pub fn save(&self, data: &SynchedData, tame: bool, put: &mut impl FnMut(&str, Tag)) {
        put(EATING_HAYSTACK, Tag::Byte(i8::from(eating(data))));
        put(BRED_KEY, Tag::Byte(i8::from(flag(data, BRED))));
        put(TEMPER, Tag::Int(self.temper));
        put(TAME_KEY, Tag::Byte(i8::from(tame)));
        if let Some(owner) = self.owner {
            put(OWNER, Tag::from_uuid(owner));
        }
    }

    pub fn load(&mut self, tag: &Compound, data: &mut SynchedData) {
        set_flag(data, EATING, tag.boolean(EATING_HAYSTACK).unwrap_or(false));
        set_flag(data, BRED, tag.boolean(BRED_KEY).unwrap_or(false));
        self.temper = tag.int(TEMPER).unwrap_or(0);
        set_flag(data, TAME, tag.boolean(TAME_KEY).unwrap_or(false));
        self.owner = uuid_of(tag.get(OWNER));
    }
}
