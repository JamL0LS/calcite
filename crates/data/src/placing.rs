use crate::BlockState;
use crate::generated::STATE_PLACING;

const MULTIFACE: u8 = 2;

impl BlockState {
    pub fn is_multiface(self) -> bool {
        self.placing() & MULTIFACE != 0
    }

    pub fn is_fire(self) -> bool {
        self.tag_flag(crate::tag_flags::FIRE)
    }

    fn placing(self) -> u8 {
        STATE_PLACING[usize::from(self.id())]
    }
}
