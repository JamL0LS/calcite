mod grid;
mod placer;
mod roof;
mod rooms;

use crate::context::Context;
use crate::generate::Stub;
use crate::geometry::Rotation;
use grid::MansionGrid;
pub use placer::PREFIX;
use placer::Placer;

const START_OFFSET: i32 = 7;
const MIN_START_Y: i32 = 60;

pub fn woodland_mansion<'g>(ctx: &mut Context) -> Option<Stub<'g>> {
    let [x, z] = [ctx.block_x(START_OFFSET), ctx.block_z(START_OFFSET)];
    if !ctx.could_valid_biome_exist_in_terrain_column(x, z) {
        return None;
    }
    let rotation = Rotation::random(&mut ctx.random);
    let start = ctx.lowest_y_in_5by5(x, z, rotation);
    if start[1] < MIN_START_Y {
        return None;
    }
    Some(Stub::new(start, move |ctx| {
        let grid = MansionGrid::new(&mut ctx.random);
        Placer::create(&mut ctx.random, start, rotation, &grid)
    }))
}
