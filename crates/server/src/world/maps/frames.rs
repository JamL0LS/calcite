use super::data::MapData;
use super::decorations::Placement;
use super::kinds::DecorationKinds;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct MapFrame {
    pub pos: [i32; 3],
    pub rotation: i32,
    pub entity_id: i32,
}

impl MapFrame {
    pub fn id(&self) -> String {
        frame_id(self.pos)
    }
}

fn frame_id([x, y, z]: [i32; 3]) -> String {
    format!("frame-{x},{y},{z}")
}

fn frame_key(entity_id: i32) -> String {
    format!("frame-{entity_id}")
}

impl MapData {
    pub(super) fn load_frame(&mut self, frame: MapFrame) {
        self.frames.insert(frame.id(), frame);
        self.add_frame_decoration(frame, None);
    }

    pub(super) fn track_frame(&mut self, frame: MapFrame, game_time: i64) {
        if let Some(existing) = self.frames.get(&frame.id()).copied()
            && existing.entity_id != frame.entity_id
        {
            self.remove_decoration(&frame_key(existing.entity_id));
        }
        self.add_frame_decoration(frame, Some(game_time));
        if self.frames.insert(frame.id(), frame) != Some(frame) {
            self.set_dirty();
        }
    }

    fn add_frame_decoration(&mut self, frame: MapFrame, game_time: Option<i64>) {
        self.add_decoration(Placement {
            kind: DecorationKinds::get().frame,
            game_time,
            key: &frame_key(frame.entity_id),
            x: f64::from(frame.pos[0]),
            z: f64::from(frame.pos[2]),
            y_rot: f64::from(frame.rotation),
            name: None,
        });
    }

    pub fn removed_from_frame(&mut self, pos: [i32; 3], entity_id: i32) {
        self.remove_decoration(&frame_key(entity_id));
        self.frames.remove(&frame_id(pos));
        self.set_dirty();
    }
}
