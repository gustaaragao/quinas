package quinas;
import quinas.lexer.*;
import quinas.parser.*;
import quinas.node.*;
import java.io.*;

public class Main
{
	public static void main(String[] args)
	{
		try
		{
			String arquivo = args.length > 0 ? args[0] : "teste/teste.qui";

			Lexer lexer =
					new Lexer(
							new PushbackReader(  
									new FileReader(arquivo), 1024));			
			Parser p = new Parser(lexer);
			Start tree = p.parse();
			tree.apply(new ASTPrinter());
		}
		catch(Exception e)
		{
			System.out.println(e.getMessage());
		}
	}
}
