pub fn slice<T>(items: Vec<T>) -> &'static [T] {
    Box::leak(items.into_boxed_slice())
}

pub fn text(text: &str) -> &'static str {
    Box::leak(text.to_owned().into_boxed_str())
}

pub fn value<T>(value: T) -> &'static T {
    Box::leak(Box::new(value))
}
