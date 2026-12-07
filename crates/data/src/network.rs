pub struct SynchronizedRegistry {
    pub name: &'static str,
    pub entries: &'static [&'static str],
}

pub struct RegistryTags {
    pub registry: &'static str,
    pub tags: &'static [Tag],
}

pub struct Tag {
    pub name: &'static str,
    pub entries: &'static [u32],
}
