package aaf.com.br.tefamel.utils;


import org.aaf.escolar.AlunoDTO;
import org.aaf.escolar.ContratoAlunoDTO;
import org.aaf.escolar.MemberDTO;

import java.util.List;

public class AppSingleton {
    public static MemberDTO loggedUser;

    public static List<ContratoAlunoDTO> contratos;

    public static AlunoDTO filho1;
    public static AlunoDTO filho2;
    public static AlunoDTO filho3;
    public static AlunoDTO filho4;
    public static AlunoDTO filho5;

    // Nome do van exibido no mapa — preenchido quando o Carro vier do backend
    public static String nomeVan;

}
