use calcite_data::{SoundEvent, item_instrument};

use crate::stack::ItemStack;
use crate::uses::{SoundRef, float, int, sound_ref};
use crate::value::Value;

const INSTRUMENT: &str = "minecraft:instrument";

pub struct Instrument<'a> {
    pub sound: SoundRef<'a>,
    pub use_duration: f32,
    pub range: f32,
    pub durability_damage: i32,
}

impl ItemStack {
    pub fn instrument(&self) -> Option<Instrument<'_>> {
        match self.component(INSTRUMENT)? {
            Value::Reference(id) => item_instrument(*id).map(|registered| Instrument {
                sound: match registered.sound_event {
                    SoundEvent::Registered(id) => SoundRef::Registered(id),
                    SoundEvent::Direct(name, range) => SoundRef::Direct(name, range),
                },
                use_duration: registered.use_duration,
                range: registered.range,
                durability_damage: registered.durability_damage,
            }),
            Value::Inline(inline) => Some(Instrument {
                sound: sound_ref(inline.field(0)),
                use_duration: float(inline.field(1)),
                range: float(inline.field(2)),
                durability_damage: int(inline.field(3)),
            }),
            _ => None,
        }
    }
}
