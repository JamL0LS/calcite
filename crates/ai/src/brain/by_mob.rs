pub trait ByMob<C: ?Sized, R> {
    fn of(&self, mob: &C) -> R;
}

pub trait ByMobMut<C: ?Sized, R> {
    fn of_mut(&self, mob: &mut C) -> R;
}

pub trait ByTarget<C: ?Sized, R> {
    fn of(&self, mob: &C, target: i32) -> R;
}

pub trait ByTargetMut<C: ?Sized, R> {
    fn of_mut(&self, mob: &mut C, target: i32) -> R;
}

pub trait OnTarget<C: ?Sized> {
    fn on(&self, mob: &mut C, target: i32);
}

#[derive(Clone, Copy, Debug)]
pub struct Fixed<R>(pub R);

#[derive(Clone, Copy, Debug)]
pub struct Ignore;

impl<C: ?Sized, R: Copy> ByMob<C, R> for Fixed<R> {
    fn of(&self, _mob: &C) -> R {
        self.0
    }
}

impl<C: ?Sized, R, F: Fn(&C) -> R> ByMob<C, R> for F {
    fn of(&self, mob: &C) -> R {
        self(mob)
    }
}

impl<C: ?Sized, R, F: Fn(&mut C) -> R> ByMobMut<C, R> for F {
    fn of_mut(&self, mob: &mut C) -> R {
        self(mob)
    }
}

impl<C: ?Sized, R: Copy> ByTarget<C, R> for Fixed<R> {
    fn of(&self, _mob: &C, _target: i32) -> R {
        self.0
    }
}

impl<C: ?Sized, R, F: Fn(&C, i32) -> R> ByTarget<C, R> for F {
    fn of(&self, mob: &C, target: i32) -> R {
        self(mob, target)
    }
}

impl<C: ?Sized, R: Copy> ByTargetMut<C, R> for Fixed<R> {
    fn of_mut(&self, _mob: &mut C, _target: i32) -> R {
        self.0
    }
}

impl<C: ?Sized, R, F: Fn(&mut C, i32) -> R> ByTargetMut<C, R> for F {
    fn of_mut(&self, mob: &mut C, target: i32) -> R {
        self(mob, target)
    }
}

impl<C: ?Sized> OnTarget<C> for Ignore {
    fn on(&self, _mob: &mut C, _target: i32) {}
}

impl<C: ?Sized, F: Fn(&mut C, i32)> OnTarget<C> for F {
    fn on(&self, mob: &mut C, target: i32) {
        self(mob, target)
    }
}
