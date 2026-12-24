package pt.alexmol.fluencezespy;

import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;

/**
 * Created by alexandre on 19-11-2015.
 */
public class NightModeOnItemSelectedListener  implements AdapterView.OnItemSelectedListener {


    public void onItemSelected(AdapterView<?> parent, View view, int pos,long id) {
        //Toast.makeText(parent.getContext(), "OnItemSelectedListener : " + pos /*+"  "+ parent.getItemAtPosition(pos).toString()*/, Toast.LENGTH_SHORT).show();

        //automatic follows the system, see MainActivity.applyAutomaticNightMode()
        Settings.nightmodeautomatic = pos == 0;
        Settings.forcenightmode = pos == 2;
        MainActivity.redesenhar = true;

    }

    @Override
    public void onNothingSelected(AdapterView<?> arg0) {
        // nao fazer nada
    }

}
