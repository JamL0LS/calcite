#[derive(Clone, Debug, Default)]
pub struct Sensing {
    seen: Vec<i32>,
    unseen: Vec<i32>,
}

impl Sensing {
    pub fn tick(&mut self) {
        self.seen.clear();
        self.unseen.clear();
    }

    pub fn cached(&self, target: i32) -> Option<bool> {
        if self.seen.contains(&target) {
            Some(true)
        } else if self.unseen.contains(&target) {
            Some(false)
        } else {
            None
        }
    }

    pub fn remember(&mut self, target: i32, visible: bool) {
        if visible {
            self.seen.push(target);
        } else {
            self.unseen.push(target);
        }
    }
}
