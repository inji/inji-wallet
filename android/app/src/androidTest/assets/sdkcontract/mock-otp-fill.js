(function () {
  // The script can be injected more than once (e.g. on every page finish); run a single loop.
  if (window.__mockOtpFillRunning) {
    return;
  }
  window.__mockOtpFillRunning = true;

  var POLL_MS = 200;
  var TIMEOUT_MS = 90000;
  var startedAt = Date.now();
  var vidFilled = false;
  var getOtpClicked = false;
  var otpFilled = false;
  var verifyClicked = false;

  function setReactValue(el, value) {
    var setter = Object.getOwnPropertyDescriptor(
      window.HTMLInputElement.prototype,
      'value',
    ).set;
    setter.call(el, value);
    el.dispatchEvent(new Event('input', {bubbles: true}));
    el.dispatchEvent(new Event('change', {bubbles: true}));
  }

  function stop() {
    window.__mockOtpFillRunning = false;
  }

  function otpInputs() {
    return document.querySelectorAll(
      '#otp_verify_input input.pincode-input-text',
    );
  }

  function fillOtp(inputs, otp) {
    otpFilled = true;
    var index = 0;
    (function next() {
      if (index >= inputs.length || index >= otp.length) {
        return;
      }
      inputs[index].focus();
      setReactValue(inputs[index], otp.charAt(index));
      index++;
      setTimeout(next, 80);
    })();
  }

  function tick() {
    // The page may have navigated since injection; re-check on every run.
    if (window.location.origin !== '__EXPECTED_ORIGIN__') {
      stop();
      return;
    }
    if (Date.now() - startedAt > TIMEOUT_MS) {
      console.log('mock-otp-fill: timed out waiting for the page');
      stop();
      return;
    }

    // Step 2: OTP screen. Checked first because the UIN/VID screen is replaced by it.
    var inputs = otpInputs();
    if (inputs.length > 0) {
      var otp = '__OTP__';
      if (!otpFilled && inputs.length >= otp.length) {
        fillOtp(inputs, otp);
      }
      var verify = document.getElementById('verify_otp');
      if (otpFilled && !verifyClicked && verify && !verify.disabled) {
        verifyClicked = true;
        verify.click();
        stop();
        return;
      }
      setTimeout(tick, POLL_MS);
      return;
    }

    // Step 1: UIN/VID screen.
    var vid = document.getElementById('Otp_vid');
    if (vid && !getOtpClicked) {
      if (!vidFilled) {
        vidFilled = true;
        setReactValue(vid, '__INDIVIDUAL_ID__');
      }
      var getOtp = document.getElementById('get_otp');
      if (getOtp && !getOtp.disabled) {
        getOtpClicked = true;
        getOtp.click();
      }
    }
    setTimeout(tick, POLL_MS);
  }

  tick();
})();
