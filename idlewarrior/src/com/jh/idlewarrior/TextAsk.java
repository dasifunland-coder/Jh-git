package com.jh.idlewarrior;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;

/**
 * 글자 한 줄 받기 (이름 바꾸기, 혈맹 이름, 가입 코드).
 * 메뉴가 떠 있는 창·배경화면 어디서 열려도 키보드를 쓸 수 있게 작은 투명 화면으로 띄운다.
 */
public class TextAsk extends Activity {
    static final int NICK = 0, CREATE = 1, JOIN = 2;
    private static final String[] TITLE = {"랭킹에 보일 이름", "새 혈맹 이름", "가입 코드 (6자리)"};
    private static final String[] HINT = {"최대 10자", "최대 10자", "친구에게 받은 코드"};

    static void open(Context c, int kind) {
        c.startActivity(new Intent(c, TextAsk.class).putExtra("k", kind).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final int kind = getIntent().getIntExtra("k", NICK);
        final EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setHint(HINT[kind]);
        in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(kind == JOIN ? 8 : 10)});
        if (kind == JOIN) in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        if (kind == NICK) { in.setText(Game.state(this).nick); in.selectAll(); }
        FrameLayout box = new FrameLayout(this);
        int p = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(p, p / 2, p, 0);
        box.addView(in);
        AlertDialog d = new AlertDialog.Builder(this, android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle(TITLE[kind])
                .setView(box)
                .setPositiveButton("확인", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface di, int w) {
                        String t = in.getText().toString();
                        if (kind == NICK) Online.setNick(TextAsk.this, t);
                        else if (kind == CREATE) Online.create(TextAsk.this, t);
                        else Online.join(TextAsk.this, t);
                    }
                })
                .setNegativeButton("취소", null)
                .create();
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { finish(); }
        });
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }
}
