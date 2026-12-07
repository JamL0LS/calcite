use crate::generated::SLOT_RANGES;

pub struct SlotRangeData {
    pub name: &'static str,
    pub slots: &'static [i32],
}

pub fn slot_ranges() -> &'static [SlotRangeData] {
    &SLOT_RANGES
}

pub fn slot_range(name: &str) -> Option<&'static SlotRangeData> {
    SLOT_RANGES.iter().find(|range| range.name == name)
}
