use zeroize::Zeroizing;
type Result<T> = std::result::Result<T, String>;
fn validate(target: &str) -> Result<()> {
    if !target.starts_with("ONYX/") || target.len() > 200 || target.contains('\0') {
        return Err("Invalid credential target".into());
    }
    Ok(())
}
#[cfg(windows)]
mod native {
    use super::*;
    use windows_sys::Win32::{
        Foundation::{GetLastError, ERROR_NOT_FOUND},
        Security::Credentials::*,
    };
    fn wide(s: &str) -> Vec<u16> {
        s.encode_utf16().chain(Some(0)).collect()
    }
    pub fn put(target: &str, secret: &str) -> Result<()> {
        validate(target)?;
        if secret.is_empty() || secret.len() > 2560 {
            return Err("Token size not supported by Windows Credential Manager".into());
        }
        let mut name = wide(target);
        let mut user = wide("ONYX OAuth");
        let mut blob = Zeroizing::new(secret.as_bytes().to_vec());
        let mut c: CREDENTIALW = unsafe { std::mem::zeroed() };
        c.Type = CRED_TYPE_GENERIC;
        c.TargetName = name.as_mut_ptr();
        c.UserName = user.as_mut_ptr();
        c.CredentialBlob = blob.as_mut_ptr();
        c.CredentialBlobSize = blob.len() as u32;
        c.Persist = CRED_PERSIST_LOCAL_MACHINE;
        if unsafe { CredWriteW(&c, 0) } == 0 {
            return Err("Windows could not securely store the refresh token".into());
        }
        Ok(())
    }
    pub fn get(target: &str) -> Result<Option<Zeroizing<String>>> {
        validate(target)?;
        let name = wide(target);
        let mut c = std::ptr::null_mut();
        if unsafe { CredReadW(name.as_ptr(), CRED_TYPE_GENERIC, 0, &mut c) } == 0 {
            if unsafe { GetLastError() } == ERROR_NOT_FOUND {
                return Ok(None);
            }
            return Err("Windows credential store unavailable".into());
        }
        let result = unsafe {
            let bytes =
                std::slice::from_raw_parts((*c).CredentialBlob, (*c).CredentialBlobSize as usize);
            let result = std::str::from_utf8(bytes)
                .map(|s| Zeroizing::new(s.to_owned()))
                .map_err(|_| "Stored token is invalid".into());
            CredFree(c.cast());
            result
        };
        result.map(Some)
    }
    pub fn delete(target: &str) -> Result<()> {
        validate(target)?;
        let name = wide(target);
        if unsafe { CredDeleteW(name.as_ptr(), CRED_TYPE_GENERIC, 0) } == 0
            && unsafe { GetLastError() } != ERROR_NOT_FOUND
        {
            return Err("Could not remove stored sign-in".into());
        }
        Ok(())
    }
}
#[cfg(windows)]
pub use native::*;
#[cfg(not(windows))]
pub fn put(_: &str, _: &str) -> Result<()> {
    Err("Windows Credential Manager required".into())
}
#[cfg(not(windows))]
pub fn get(_: &str) -> Result<Option<Zeroizing<String>>> {
    Err("Windows Credential Manager required".into())
}
#[cfg(not(windows))]
pub fn delete(_: &str) -> Result<()> {
    Err("Windows Credential Manager required".into())
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rejects_other_apps() {
        assert!(validate("OtherApp/token").is_err());
        assert!(validate("ONYX/test\0bad").is_err());
    }
    #[cfg(windows)]
    #[test]
    fn windows_secure_store_roundtrip() {
        let target = format!("ONYX/test-{}", std::process::id());
        put(&target, "synthetic-test-token-not-a-login").unwrap();
        assert_eq!(
            get(&target).unwrap().unwrap().as_str(),
            "synthetic-test-token-not-a-login"
        );
        delete(&target).unwrap();
        assert!(get(&target).unwrap().is_none());
    }
}
