package tools.calc;

import core.app.Action;
import core.app.Param;
import tools.ActionApp;

import java.util.List;

public final class CalcApp extends ActionApp {

    public CalcApp() {
        super("calc", "Calc", "Calculate expressions and convert units");
    }

    @Override
    protected String intro() {
        return "e.g. eval (2+3)*4^2, eval 15% * 80, convert 72 f c, convert 5 km mi";
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("eval", "Result of an expression: + - * / ^ % ! ( ), sqrt, sin (degrees), log, pi…",
                        List.of(Param.rest("expression", "Expression, e.g. (2+3)*4^2")),
                        args -> Calculator.format(Calculator.evaluate(args.require("expression")), 12)),
                new Action("convert", "Convert a value between units, e.g. convert 72 f c",
                        List.of(Param.required("value", "Number"),
                                Param.required("from", "Unit to convert from, e.g. km, lb, f, GB"),
                                Param.required("to", "Unit to convert to, e.g. mi, kg, c, MiB")),
                        args -> Units.convert(args.require("value"), args.require("from"), args.require("to"))));
    }
}
