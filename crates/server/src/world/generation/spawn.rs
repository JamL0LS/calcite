use calcite_nbt::Compound;
use calcite_world::Chunk;
use calcite_worldgen::BiomeRegion;
use calcite_worldgen::seeding::AnyRandom;
use calcite_worldgen::template::Conditions;

use crate::world::Level;
use crate::world::chunk_map::ChunkPos;

pub struct OriginalSpawn<'a> {
    pub level: &'a Level,
    pub chunk: &'a Chunk,
    pub biomes: &'a BiomeRegion,
    pub region_random: &'a mut AnyRandom,
    pub seed: i64,
    pub pos: ChunkPos,
    pub conditions: Conditions,
}

#[derive(Default)]
pub struct SpawnedMobs {
    pub tags: Vec<Compound>,
    pub created: usize,
}

pub type SpawnOriginal = fn(OriginalSpawn) -> SpawnedMobs;

#[derive(Clone, Copy)]
pub struct OriginalMobs {
    pub spawn: SpawnOriginal,
    pub spawn_mobs: bool,
}

impl Level {
    pub(super) fn spawn_original_mobs(&mut self, pos: ChunkPos, mobs: OriginalMobs) {
        let Some(noise) = self.generator.worldgen() else {
            return;
        };
        if !mobs.spawn_mobs || !noise.spawns_original_mobs() {
            return;
        }
        let noise = std::sync::Arc::clone(noise);
        self.settle(pos);
        let biomes = self.biome_region(&noise, pos);
        let mut region_random = noise.region_random(pos);
        let Some(mut proto) = self.protos.remove(&pos) else {
            return;
        };
        let spawn = OriginalSpawn {
            level: self,
            chunk: &proto.chunk,
            biomes: &biomes,
            region_random: &mut region_random,
            seed: noise.seed(),
            pos,
            conditions: self.placing_conditions(),
        };
        let spawned = (mobs.spawn)(spawn);
        for tag in spawned.tags {
            proto.add_entity(tag);
        }
        self.worldgen_entities.created += spawned.created;
        self.protos.insert(pos, proto);
    }
}
