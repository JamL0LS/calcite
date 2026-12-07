use crate::feature::defs::{BlockSet, IntDef, PlacedId, PredicateDef, ProviderDef, StateId};
use calcite_data::Direction;

pub struct NeighborSpreadDef {
    pub block: ProviderDef,
    pub accepted: BlockSet,
    pub can_replace: PredicateDef,
    pub attempts: IntDef,
    pub xz_offset: IntDef,
    pub y_offset: IntDef,
}

pub struct PillarDef {
    pub block: ProviderDef,
    pub can_replace: PredicateDef,
    pub direction: Direction,
    pub chance: f32,
    pub cap: Option<PlacedId>,
}

pub struct PatchySquareDef {
    pub block: ProviderDef,
    pub project_through: PredicateDef,
    pub size: IntDef,
    pub max_projection: i32,
}

pub struct ColumnsDef {
    pub block: ProviderDef,
    pub continue_through: PredicateDef,
    pub can_replace: PredicateDef,
    pub cannot_place_on: BlockSet,
    pub cluster_reach: IntDef,
    pub column_count: IntDef,
    pub column_reach: IntDef,
    pub height: IntDef,
}

pub struct FungusDef {
    pub base: StateId,
    pub stem: StateId,
    pub hat: StateId,
    pub decor: StateId,
    pub replaceable: PredicateDef,
    pub planted: bool,
}
