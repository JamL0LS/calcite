use std::cell::RefCell;

use super::super::functions::Thrown;

pub const IDENTIFIER_EXCEPTION: &str = "net.minecraft.IdentifierException";

thread_local! {
    static ESCAPED: RefCell<Option<Thrown>> = const { RefCell::new(None) };
}

pub fn throw(thrown: Thrown) {
    ESCAPED.with(|escaped| {
        escaped.borrow_mut().get_or_insert(thrown);
    });
}

pub fn take() -> Option<Thrown> {
    ESCAPED.with(|escaped| escaped.borrow_mut().take())
}

pub fn clear() {
    ESCAPED.with(|escaped| *escaped.borrow_mut() = None);
}
