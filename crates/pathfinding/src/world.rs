use calcite_data::BlockState;
pub use calcite_physics::Aabb;
use calcite_physics::BlockEntityShape;

pub trait PathWorld {
    fn block_state(&self, x: i32, y: i32, z: i32) -> BlockState;

    fn min_y(&self) -> i32;

    fn sea_level(&self) -> i32;

    fn border_blocks(&self, _mob_position: [f64; 3], _area: &Aabb) -> bool {
        false
    }

    fn block_entity_shape(&self, _pos: [i32; 3]) -> Option<BlockEntityShape> {
        None
    }

    fn capture_path_debug(&self) -> bool {
        false
    }
}
