use calcite_java::gson::push_string;
use calcite_java::{hash_map_order, string_hash};
use calcite_nbt::{Compound, Tag};

#[derive(Debug, Clone, PartialEq)]
pub enum Component {
    Text(String),
    Translatable {
        key: &'static str,
        args: Vec<Component>,
        extra: Vec<Component>,
    },
    Tag(Tag),
}

impl Component {
    pub fn translatable(key: &'static str, args: Vec<Component>) -> Component {
        Component::Translatable {
            key,
            args,
            extra: Vec::new(),
        }
    }

    pub fn plain_text(&self) -> String {
        crate::plain_text(&self.to_nbt())
    }

    pub fn to_json(&self) -> String {
        let mut out = String::new();
        self.push_json(&mut out);
        out
    }

    fn push_json(&self, out: &mut String) {
        match self {
            Component::Text(text) => push_string(out, text, false),
            Component::Tag(tag) => push_string(out, &crate::plain_text(tag), false),
            Component::Translatable { key, args, extra } => {
                out.push_str("{\"translate\":");
                push_string(out, key, false);
                for (name, list) in [("with", args), ("extra", extra)] {
                    if list.is_empty() {
                        continue;
                    }
                    out.push_str(",\"");
                    out.push_str(name);
                    out.push_str("\":[");
                    for (index, component) in list.iter().enumerate() {
                        if index > 0 {
                            out.push(',');
                        }
                        component.push_json(out);
                    }
                    out.push(']');
                }
                out.push('}');
            }
        }
    }

    pub fn to_nbt(&self) -> Tag {
        match self {
            Component::Text(text) => Tag::String(text.clone()),
            Component::Tag(tag) => tag.clone(),
            Component::Translatable { key, args, extra } => {
                let mut fields = vec![("translate", Tag::String((*key).to_owned()))];
                for (name, list) in [("with", args), ("extra", extra)] {
                    if !list.is_empty() {
                        fields.push((
                            name,
                            Tag::List(list.iter().map(Component::to_nbt).collect()),
                        ));
                    }
                }
                let hashes: Vec<i32> = fields.iter().map(|(name, _)| string_hash(name)).collect();
                let mut slots: Vec<Option<(&str, Tag)>> = fields.into_iter().map(Some).collect();
                let mut compound = Compound::new();
                for index in hash_map_order(&hashes) {
                    let (name, tag) = slots[index].take().expect("each index appears once");
                    compound.insert(name.to_owned(), tag);
                }
                Tag::Compound(compound)
            }
        }
    }
}
