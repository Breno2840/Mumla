package se.lublin.mumla.preference;

import static se.lublin.mumla.app.DialogUtils.showAllNewsDialog;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import se.lublin.mumla.BuildConfig;
import se.lublin.mumla.R;
import se.lublin.mumla.Settings;

public class AboutSettingsFragment extends Fragment {
    public AboutSettingsFragment() {
        super(R.layout.fragment_about);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView versionValue = view.findViewById(R.id.about_version_value);
        TextView versionDetails = view.findViewById(R.id.about_version_details);
        versionValue.setText(getString(R.string.about_version_format,
                BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE));

        String details = "";
        if (BuildConfig.FLAVOR.equals("foss")) {
            details = getString(R.string.about_foss_build);
        } else if (BuildConfig.FLAVOR.equals("beta")) {
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            formatter.setTimeZone(TimeZone.getTimeZone("UTC"));
            details = getString(R.string.about_beta_build,
                    formatter.format(new Date(BuildConfig.TIMESTAMP)));
        } else if (BuildConfig.FLAVOR.equals("donation")) {
            details = getString(R.string.donation_thanks);
        }
        versionDetails.setText(details);
        versionDetails.setVisibility(details.isEmpty() ? View.GONE : View.VISIBLE);

        view.findViewById(R.id.about_version_card).setOnClickListener(v ->
                Settings.getInstance(requireContext()).resetNewsShownVersion());
        view.findViewById(R.id.about_project).setOnClickListener(v ->
                openUrl("https://github.com/Breno2840/Mumla"));
        view.findViewById(R.id.about_upstream).setOnClickListener(v ->
                openUrl("https://gitlab.com/quite/mumla"));
        view.findViewById(R.id.about_updates).setOnClickListener(v ->
                showAllNewsDialog(requireContext()));
        view.findViewById(R.id.about_acknowledgements).setOnClickListener(v ->
                openUrl("https://github.com/Breno2840/Mumla/graphs/contributors"));
        view.findViewById(R.id.about_license_gpl).setOnClickListener(v ->
                openUrl("https://www.gnu.org/licenses/gpl-3.0.html"));
        view.findViewById(R.id.about_license_apache).setOnClickListener(v ->
                openUrl("https://www.apache.org/licenses/LICENSE-2.0"));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (((AppCompatActivity) requireActivity()).getSupportActionBar() != null) {
            ((AppCompatActivity) requireActivity()).getSupportActionBar().setTitle(R.string.about);
        }
    }

    private void openUrl(String url) {
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }
}
