use crate::feature::defs::Weighted;
use crate::template::TemplateId;
use crate::template::geometry::Rotation;

pub struct TemplateEntryDef {
    pub template: TemplateId,
    pub rotations: &'static [Rotation],
}

pub struct TemplateFeatureDef {
    pub templates: Weighted<TemplateEntryDef>,
    pub processors: Option<u16>,
}

pub struct FossilDef {
    pub fossils: &'static [TemplateId],
    pub overlays: &'static [TemplateId],
    pub fossil_processors: u16,
    pub overlay_processors: u16,
    pub max_empty_corners: i32,
}
