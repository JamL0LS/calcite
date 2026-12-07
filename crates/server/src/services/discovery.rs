use std::collections::HashMap;

use serde_json::Value;

const OFFLINE: &str = "offline";

#[derive(Clone, Copy, PartialEq, Eq, Hash)]
pub enum Service {
    Authentication,
    Session,
    Profiles,
}

impl Service {
    pub fn java_name(self) -> &'static str {
        match self {
            Service::Authentication => "AUTHENTICATION",
            Service::Session => "SESSION",
            Service::Profiles => "PROFILES",
        }
    }

    fn field(self) -> &'static str {
        match self {
            Service::Authentication => "authentication",
            Service::Session => "session",
            Service::Profiles => "profiles",
        }
    }
}

pub struct Discovery {
    pub offline: bool,
    endpoints: HashMap<(Service, String), String>,
}

impl Discovery {
    pub fn parse(body: &str) -> Result<Discovery, String> {
        let malformed = || format!("Failed to read value {body}");
        let response: Value = serde_json::from_str(body).map_err(|_| malformed())?;
        let Value::Object(response) = response else {
            return Err(malformed());
        };
        let offline = response.get("environment").and_then(Value::as_str) == Some(OFFLINE);
        let mut endpoints = HashMap::new();
        for service in [Service::Authentication, Service::Session, Service::Profiles] {
            let listed = response
                .get("discovery")
                .and_then(|discovery| discovery.get(service.field()))
                .and_then(|endpoints| endpoints.get("endpoints"))
                .and_then(Value::as_object);
            for (key, endpoint) in listed.into_iter().flatten() {
                if let Some(uri) = endpoint.get("uri").and_then(Value::as_str) {
                    endpoints.insert((service, key.clone()), uri.to_owned());
                }
            }
        }
        Ok(Discovery { offline, endpoints })
    }

    pub fn endpoint(&self, service: Service, key: &str) -> Option<&str> {
        self.endpoints
            .get(&(service, key.to_owned()))
            .map(String::as_str)
    }
}
