use crate::path_type::PathType;
use crate::table::FlatTable;

pub const NO_NODE: u32 = u32::MAX;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Node {
    pub x: i32,
    pub y: i32,
    pub z: i32,
    pub heap_index: i32,
    pub g: f32,
    pub h: f32,
    pub f: f32,
    pub came_from: u32,
    pub closed: bool,
    pub walked_distance: f32,
    pub cost_malus: f32,
    pub path_type: PathType,
}

impl Node {
    pub fn new(x: i32, y: i32, z: i32) -> Node {
        Node {
            x,
            y,
            z,
            heap_index: -1,
            g: 0.0,
            h: 0.0,
            f: 0.0,
            came_from: NO_NODE,
            closed: false,
            walked_distance: 0.0,
            cost_malus: 0.0,
            path_type: PathType::Blocked,
        }
    }

    pub fn position(&self) -> [i32; 3] {
        [self.x, self.y, self.z]
    }

    pub fn in_open_set(&self) -> bool {
        self.heap_index >= 0
    }

    pub fn distance_to(&self, [x, y, z]: [i32; 3]) -> f32 {
        let dx = x.wrapping_sub(self.x) as f32;
        let dy = y.wrapping_sub(self.y) as f32;
        let dz = z.wrapping_sub(self.z) as f32;
        (dx * dx + dy * dy + dz * dz).sqrt()
    }

    pub fn distance_to_xz(&self, [x, _, z]: [i32; 3]) -> f32 {
        let dx = x.wrapping_sub(self.x) as f32;
        let dz = z.wrapping_sub(self.z) as f32;
        (dx * dx + dz * dz).sqrt()
    }

    pub fn distance_manhattan(&self, [x, y, z]: [i32; 3]) -> f32 {
        let dx = x.wrapping_sub(self.x).wrapping_abs() as f32;
        let dy = y.wrapping_sub(self.y).wrapping_abs() as f32;
        let dz = z.wrapping_sub(self.z).wrapping_abs() as f32;
        dx + dy + dz
    }

    pub fn moved_to(&self, x: i32, y: i32, z: i32) -> Node {
        Node { x, y, z, ..*self }
    }
}

pub fn node_hash(x: i32, y: i32, z: i32) -> i32 {
    y & 0xFF
        | (x & 32767).wrapping_shl(8)
        | (z & 32767).wrapping_shl(24)
        | if x < 0 { i32::MIN } else { 0 }
        | if z < 0 { 32768 } else { 0 }
}

#[derive(Default)]
pub struct Nodes {
    arena: Vec<Node>,
    by_hash: FlatTable<i32, u32>,
}

impl Nodes {
    pub fn clear(&mut self) {
        self.arena.clear();
        self.by_hash.clear();
    }

    pub fn push(&mut self, node: Node) -> u32 {
        let id = self.arena.len() as u32;
        self.arena.push(node);
        id
    }

    pub fn get_or_create(&mut self, x: i32, y: i32, z: i32) -> u32 {
        let hash = node_hash(x, y, z);
        if let Some(id) = self.by_hash.get(hash) {
            return id;
        }
        let id = self.arena.len() as u32;
        self.arena.push(Node::new(x, y, z));
        self.by_hash.insert(hash, id);
        id
    }
}

impl std::ops::Index<u32> for Nodes {
    type Output = Node;

    fn index(&self, id: u32) -> &Node {
        &self.arena[id as usize]
    }
}

impl std::ops::IndexMut<u32> for Nodes {
    fn index_mut(&mut self, id: u32) -> &mut Node {
        &mut self.arena[id as usize]
    }
}
