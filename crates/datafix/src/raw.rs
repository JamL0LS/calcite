use calcite_nbt::Tag;

use crate::layout::{Schema, Ty};
use crate::tag::{get, get_mut, remove, set};
use crate::walk::walk;

const READ: &str = "\u{0}last_read";

pub fn remember(schema: &Schema, root: Ty, data: &mut Tag, overwrite: bool) {
    for ty in [Ty::BlockEntity, Ty::Entity] {
        walk(schema, root, data, ty, &mut |record| {
            if overwrite || get(record, READ).is_none() {
                let mut raw = record.clone();
                strip(&mut raw);
                set(record, READ, raw);
            }
        });
    }
}

pub fn restore(record: &mut Tag, field: &str) {
    match get(record, READ).and_then(|raw| get(raw, field)).cloned() {
        Some(raw) => set(record, field, raw),
        None => {
            remove(record, field);
        }
    }
}

pub fn strip(tag: &mut Tag) {
    match tag {
        Tag::Compound(compound) => {
            compound.remove(READ);
            compound.values_mut().for_each(strip);
        }
        Tag::List(items) => items.iter_mut().for_each(strip),
        _ => {}
    }
}

pub fn raw_mut(record: &mut Tag) -> Option<&mut Tag> {
    get_mut(record, READ)
}
