use std::cell::Cell;
use std::panic::{AssertUnwindSafe, catch_unwind, resume_unwind};

use calcite_loot::Escaped;

thread_local! {
    static SUPPRESSING: Cell<u32> = const { Cell::new(0) };
}

pub fn uncaught<T>(result: Result<T, Escaped>) -> T {
    match result {
        Ok(value) => value,
        Err(escaped) if SUPPRESSING.get() > 0 => resume_unwind(Box::new(escaped)),
        Err(Escaped(exception)) => panic!("{exception}"),
    }
}

pub fn suppressing<T>(run: impl FnOnce() -> T) -> Result<T, Escaped> {
    SUPPRESSING.set(SUPPRESSING.get() + 1);
    let outcome = catch_unwind(AssertUnwindSafe(run));
    SUPPRESSING.set(SUPPRESSING.get() - 1);
    outcome.map_err(|panic| match panic.downcast::<Escaped>() {
        Ok(escaped) => *escaped,
        Err(other) => resume_unwind(other),
    })
}
