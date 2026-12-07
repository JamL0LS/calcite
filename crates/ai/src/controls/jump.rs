use super::Controlled;

#[derive(Clone, Copy, Debug, Default)]
pub struct JumpControl {
    jump: bool,
}

impl JumpControl {
    pub fn jump(&mut self) {
        self.jump = true;
    }

    pub fn wants_jump(&self) -> bool {
        self.jump
    }

    pub fn take_jump(&mut self) -> bool {
        std::mem::take(&mut self.jump)
    }

    pub fn tick(&mut self, mob: &mut (impl Controlled + ?Sized)) {
        mob.set_jumping(self.jump);
        self.jump = false;
    }
}
