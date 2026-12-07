use calcite_nbt::{Compound, Tag};

use super::container::Container;
use super::int_or;

pub const HOPPER_SIZE: usize = 5;
const NO_COOLDOWN: i32 = -1;

#[derive(Clone, Debug, PartialEq)]
pub struct Hopper {
    pub container: Container,
    pub cooldown: i32,
    pub ticked: i64,
}

impl Hopper {
    pub fn new() -> Hopper {
        Hopper {
            container: Container::new(HOPPER_SIZE, true),
            cooldown: NO_COOLDOWN,
            ticked: 0,
        }
    }

    pub fn load(&self, tag: &Compound) -> Hopper {
        Hopper {
            container: Container::load(tag, HOPPER_SIZE, true),
            cooldown: int_or(tag, "TransferCooldown", NO_COOLDOWN),
            ticked: self.ticked,
        }
    }

    pub fn save(&self, tag: &mut Compound) {
        self.container.save(tag);
        tag.insert("TransferCooldown".to_owned(), Tag::Int(self.cooldown));
    }
}
