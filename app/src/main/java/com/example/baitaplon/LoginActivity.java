package com.example.baitaplon;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.baitaplon.network.ApiCallback;
import com.example.baitaplon.network.ApiClient;
import com.example.baitaplon.network.ApiModels.AuthResponse;
import com.example.baitaplon.network.ApiModels.Credentials;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.regex.Pattern;

/** Đăng nhập hoặc đăng ký tài khoản; dữ liệu được kiểm tra ngay trên máy trước khi gửi lên máy chủ. */
public class LoginActivity extends AppCompatActivity {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,20}$");

    private boolean registerMode;
    private boolean busy;
    private TextView title, subtitle, errorText;
    private TextInputLayout usernameLayout, passwordLayout, confirmLayout;
    private TextInputEditText username, password, confirm;
    private MaterialButton submit, toggle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_login);
        // Đệm đáy theo bàn phím để vuốt lên được tới các nút bị che
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        title = findViewById(R.id.login_title);
        subtitle = findViewById(R.id.login_subtitle);
        errorText = findViewById(R.id.login_error);
        usernameLayout = findViewById(R.id.login_username_layout);
        passwordLayout = findViewById(R.id.login_password_layout);
        confirmLayout = findViewById(R.id.login_confirm_layout);
        username = findViewById(R.id.login_username);
        password = findViewById(R.id.login_password);
        confirm = findViewById(R.id.login_confirm);
        submit = findViewById(R.id.login_submit);
        toggle = findViewById(R.id.login_toggle);

        if (savedInstanceState != null) registerMode = savedInstanceState.getBoolean("register");
        applyMode();

        toggle.setOnClickListener(v -> {
            registerMode = !registerMode;
            applyMode();
        });
        submit.setOnClickListener(v -> submit());
        // Gõ lại vào ô nào thì xóa lỗi của ô đó
        clearErrorOnTyping(username, usernameLayout);
        clearErrorOnTyping(password, passwordLayout);
        clearErrorOnTyping(confirm, confirmLayout);
        // Phím Enter/Done trên bàn phím cũng gửi biểu mẫu
        password.setOnEditorActionListener((v, actionId, event) -> {
            if (!registerMode && actionId == EditorInfo.IME_ACTION_DONE) { submit(); return true; }
            return false;
        });
        confirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); return true; }
            return false;
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("register", registerMode);
    }

    /** Đổi chữ và các ô nhập theo chế độ Đăng nhập / Đăng ký. */
    private void applyMode() {
        title.setText(registerMode ? "R E G I S T E R" : "L O G   I N");
        subtitle.setText(registerMode ? "Create an account to join the leaderboards"
                : "Log in to put your scores on the leaderboards");
        confirmLayout.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        submit.setText(registerMode ? "Create account" : "Log in");
        toggle.setText(registerMode ? "Already have an account? Log in" : "No account yet? Register");
        password.setImeOptions(registerMode ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE);
        clearErrors();
    }

    private static void clearErrorOnTyping(TextInputEditText field, TextInputLayout layout) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { layout.setError(null); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void clearErrors() {
        usernameLayout.setError(null);
        passwordLayout.setError(null);
        confirmLayout.setError(null);
        errorText.setVisibility(View.GONE);
    }

    /** Kiểm tra từng ô; có lỗi thì hiện ngay dưới ô đó (setError) và không gửi. */
    private boolean validate() {
        clearErrors();
        boolean ok = true;
        String user = text(username).trim();
        String pass = text(password);
        if (user.isEmpty()) {
            usernameLayout.setError("Enter a username");
            ok = false;
        } else if (registerMode && !USERNAME.matcher(user).matches()) {
            usernameLayout.setError("3-20 characters: letters, digits or _");
            ok = false;
        }
        if (pass.isEmpty()) {
            passwordLayout.setError("Enter a password");
            ok = false;
        } else if (registerMode && pass.length() < 6) {
            passwordLayout.setError("At least 6 characters");
            ok = false;
        }
        if (registerMode && !text(confirm).equals(pass)) {
            confirmLayout.setError("Passwords don't match");
            ok = false;
        }
        return ok;
    }

    private void submit() {
        if (busy || !validate()) return;
        setBusy(true);
        Credentials body = new Credentials(text(username).trim(), text(password));
        ApiCallback<AuthResponse> callback = new ApiCallback<AuthResponse>() {
            @Override
            public void onOk(AuthResponse user) {
                SessionManager.save(LoginActivity.this, user);
                Utils.showToast(LoginActivity.this, "Welcome, " + user.username + "!");
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String message) {
                setBusy(false);
                errorText.setText(message);
                errorText.setVisibility(View.VISIBLE);
            }
        };
        if (registerMode) {
            ApiClient.api(this).register(body).enqueue(callback);
        } else {
            ApiClient.api(this).login(body).enqueue(callback);
        }
    }

    private void setBusy(boolean value) {
        busy = value;
        submit.setEnabled(!value);
        toggle.setEnabled(!value);
    }

    private static String text(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }
}
