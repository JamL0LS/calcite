use super::PlayListener;

impl PlayListener {
    pub fn post_effects(&self) -> &[String] {
        self.carried.post_effects()
    }

    pub fn add_post_effect(&mut self, id: &str) -> bool {
        self.carried.add_post_effect(id)
    }

    pub fn clear_post_effects(&mut self) -> bool {
        self.carried.clear_post_effects()
    }

    pub fn remove_post_effect(&mut self, id: &str) -> bool {
        self.carried.remove_post_effect(id)
    }
}
