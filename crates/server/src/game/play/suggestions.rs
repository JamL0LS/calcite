pub struct SuggestionRequest {
    pub id: i32,
    pub command: String,
}

#[derive(Default)]
pub struct SuggestionRequests {
    pending: Option<SuggestionRequest>,
    budget: bool,
    ready: Option<SuggestionRequest>,
}

impl SuggestionRequests {
    pub fn request(&mut self, request: SuggestionRequest) -> bool {
        self.pending.replace(request).is_none() && self.budget
    }

    pub fn take_scheduled(&mut self) -> Option<SuggestionRequest> {
        self.take()
    }

    pub fn tick(&mut self) {
        self.budget = true;
        self.ready = self.take();
    }

    pub fn take_ready(&mut self) -> Option<SuggestionRequest> {
        self.ready.take()
    }

    fn take(&mut self) -> Option<SuggestionRequest> {
        if !self.budget {
            return None;
        }
        let request = self.pending.take()?;
        self.budget = false;
        Some(request)
    }
}
