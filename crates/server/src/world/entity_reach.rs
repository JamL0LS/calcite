use std::ops::RangeInclusive;

use calcite_java::mth::floor;
use calcite_physics::Aabb;

const SECTION_SHIFT: i32 = 4;
const HORIZONTAL_MARGIN: f64 = 2.0;
const BELOW_MARGIN: f64 = 4.0;

pub fn section_reach(area: &Aabb) -> [RangeInclusive<i64>; 3] {
    let section = |value: f64| i64::from(floor(value) >> SECTION_SHIFT);
    [
        section(area.min[0] - HORIZONTAL_MARGIN)..=section(area.max[0] + HORIZONTAL_MARGIN),
        section(area.min[1] - BELOW_MARGIN)..=section(area.max[1]),
        section(area.min[2] - HORIZONTAL_MARGIN)..=section(area.max[2] + HORIZONTAL_MARGIN),
    ]
}

pub fn reaches(area: &Aabb, position: [f64; 3]) -> bool {
    let reach = section_reach(area);
    (0..3).all(|axis| reach[axis].contains(&i64::from(floor(position[axis]) >> SECTION_SHIFT)))
}
